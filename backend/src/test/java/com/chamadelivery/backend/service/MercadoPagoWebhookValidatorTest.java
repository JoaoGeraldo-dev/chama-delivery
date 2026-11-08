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

class MercadoPagoWebhookValidatorTest {
    private final String secret = "segredo_exclusivo_para_testes_unitarios";

    private String signed(String id, String requestId, String ts) throws Exception {
        String manifest = "id:" + id.toLowerCase(Locale.ROOT) + ";"
                + (requestId == null || requestId.isEmpty() ? "" : "request-id:" + requestId + ";")
                + "ts:" + ts + ";";
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "ts=" + ts + ",v1=" + HexFormat.of().formatHex(
                mac.doFinal(manifest.getBytes(StandardCharsets.UTF_8)));
    }

    @Test void aceitaTimestampEmSegundos() throws Exception {
        String id = "ORDTST01M6S9DEPJNSF1YMZN4AC98PQ6";
        String ts = String.valueOf(Instant.now().getEpochSecond());
        assertDoesNotThrow(() -> MercadoPagoWebhookValidator.validar(
                signed(id, "req_ord", ts), "req_ord", id, secret));
    }

    @Test void aceitaTimestampEmMilissegundos() throws Exception {
        String id = "ORDTST01M6S9DEPJNSF1YMZN4AC98PQ6";
        String ts = String.valueOf(Instant.now().toEpochMilli());
        assertDoesNotThrow(() -> MercadoPagoWebhookValidator.validar(
                signed(id, "req_ord", ts), "req_ord", id, secret));
    }

    @Test void aceitaAusenciaDeRequestIdSeHmacNaoIncluiEssePar() throws Exception {
        String ts = String.valueOf(Instant.now().getEpochSecond());
        assertDoesNotThrow(() -> MercadoPagoWebhookValidator.validar(
                signed("123456789", null, ts), null, "123456789", secret));
    }

    @Test void rejeitaAlteracaoDoId() throws Exception {
        String ts = String.valueOf(Instant.now().toEpochMilli());
        String assinatura = signed("ORDTST01M6S9DEPJNSF1YMZN4AC98PQ6", "req_ord", ts);
        assertThrows(ResponseStatusException.class, () -> MercadoPagoWebhookValidator.validar(
                assinatura, "req_ord", "ORDTST01M6S9DEPJNSF1YMZN4AC98PQ7", secret));
    }

    @Test void rejeitaSegredoErrado() throws Exception {
        String ts = String.valueOf(Instant.now().getEpochSecond());
        String assinatura = signed("123456789", "req", ts);
        assertThrows(ResponseStatusException.class, () -> MercadoPagoWebhookValidator.validar(
                assinatura, "req", "123456789", "segredo_incorreto"));
    }

    @Test void aceitaReenvioAssinadoDepoisDe48Horas() throws Exception {
        String ts = String.valueOf(Instant.now().minusSeconds(48 * 3600).getEpochSecond());
        assertDoesNotThrow(() -> MercadoPagoWebhookValidator.validar(
                signed("123456789", "req", ts), "req", "123456789", secret));
    }

    @Test void rejeitaAssinaturaComMaisDe7Dias() throws Exception {
        String ts = String.valueOf(Instant.now().minusSeconds(8 * 24 * 3600).getEpochSecond());
        assertThrows(ResponseStatusException.class, () -> MercadoPagoWebhookValidator.validar(
                signed("123456789", "req", ts), "req", "123456789", secret));
    }

    @Test void rejeitaAssinaturaAusente() {
        assertThrows(ResponseStatusException.class, () -> MercadoPagoWebhookValidator.validar(
                null, "req", "123456789", secret));
    }
}
