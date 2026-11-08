package com.chamadelivery.backend.service;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/** Regressão para o diagnóstico real hipotese=id_sem_minusculas do simulador de Orders. */
class MercadoPagoWebhookCaseOriginalTest {
    private static final String SEGREDO = "CHAMA_FAKE_SECRET_SO_PARA_TESTES_HMAC";
    private static final String ID = "ORDTST01M6S9DEPJNSF1YMZN4AC98PQ6";

    private String assinar(String idNoManifest, String requestId, String timestamp, String segredo) throws Exception {
        String manifest = "id:" + idNoManifest + ";"
                + (requestId == null ? "" : "request-id:" + requestId + ";")
                + "ts:" + timestamp + ";";
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "ts=" + timestamp + ",v1="
                + HexFormat.of().formatHex(mac.doFinal(manifest.getBytes(StandardCharsets.UTF_8)));
    }

    @Test void aceitaOrderMaiusculaAssinadaLiteralmenteComoSimulador() throws Exception {
        String ts = String.valueOf(Instant.now().getEpochSecond());
        String assinatura = assinar(ID, "req-123", ts, SEGREDO);
        assertDoesNotThrow(() -> MercadoPagoWebhookValidator.validar(assinatura, "req-123", ID, SEGREDO));
    }

    @Test void preservaCompatibilidadeComIdNormalizadoEmMinusculas() throws Exception {
        String ts = String.valueOf(Instant.now().getEpochSecond());
        String assinatura = assinar(ID.toLowerCase(Locale.ROOT), "req-123", ts, SEGREDO);
        assertDoesNotThrow(() -> MercadoPagoWebhookValidator.validar(assinatura, "req-123", ID, SEGREDO));
    }

    @Test void naoAceitaMudancaDeRequestIdMesmoComMaiusculas() throws Exception {
        String ts = String.valueOf(Instant.now().getEpochSecond());
        String assinatura = assinar(ID, "req-original", ts, SEGREDO);
        assertThrows(ResponseStatusException.class,
                () -> MercadoPagoWebhookValidator.validar(assinatura, "req-adulterado", ID, SEGREDO));
    }

    @Test void naoAceitaOutroSegredoMesmoComMaiusculas() throws Exception {
        String ts = String.valueOf(Instant.now().getEpochSecond());
        String assinatura = assinar(ID, "req-123", ts, "OUTRA_CHAVE_DE_TESTE");
        assertThrows(ResponseStatusException.class,
                () -> MercadoPagoWebhookValidator.validar(assinatura, "req-123", ID, SEGREDO));
    }

    @Test void naoAceitaModificacaoDoIdComHmacDoOriginal() throws Exception {
        String ts = String.valueOf(Instant.now().getEpochSecond());
        String assinatura = assinar(ID, "req-123", ts, SEGREDO);
        String outroId = "ORDTST01M6S9DEPJNSF1YMZN4AC98PQ7";
        assertThrows(ResponseStatusException.class,
                () -> MercadoPagoWebhookValidator.validar(assinatura, "req-123", outroId, SEGREDO));
    }

    @Test void naoAceitaAssinaturaVencidaMesmoComIdOriginal() throws Exception {
        String ts = String.valueOf(Instant.now().minusSeconds(8L * 24 * 3600).getEpochSecond());
        String assinatura = assinar(ID, "req-123", ts, SEGREDO);
        assertThrows(ResponseStatusException.class,
                () -> MercadoPagoWebhookValidator.validar(assinatura, "req-123", ID, SEGREDO));
    }
}
