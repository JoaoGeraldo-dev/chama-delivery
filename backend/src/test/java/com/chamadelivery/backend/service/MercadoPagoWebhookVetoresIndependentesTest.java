package com.chamadelivery.backend.service;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

/** Vetores independentes, com valor esperado fixo calculado por Python hmac. */
class MercadoPagoWebhookVetoresIndependentesTest {
    @Test void verificaHmacSha256ContraVetorIndependente() throws Exception {
        String segredo = "CHAMA_TEST_VECTOR_SECRET_NOT_A_REAL_KEY";
        String manifest = "id:ordtst01abcdef;request-id:req-2026-fixed;ts:1762516800000;";
        assertEquals("bee0372bb15ebe02ea6c8af1d5a50d14645c9e19df71c476708b8ce84d40ffbc",
                MercadoPagoWebhookValidator.calcularHmacHex(manifest, segredo));
    }

    @Test void naoAceitaAssinaturaDeVarianteDiferenteMesmoEmDiagnostico() throws Exception {
        String segredo = "CHAMA_TEST_VECTOR_SECRET_NOT_A_REAL_KEY";
        String ts = String.valueOf(Instant.now().toEpochMilli());
        String manifestSemRequestId = "id:ordtst01abcdef;ts:" + ts + ";";
        String hashDaVariante = MercadoPagoWebhookValidator.calcularHmacHex(manifestSemRequestId, segredo);
        assertThrows(ResponseStatusException.class, () -> MercadoPagoWebhookValidator.validar(
                "ts=" + ts + ",v1=" + hashDaVariante,
                "request-id-que-nao-foi-assinado", "ORDTST01ABCDEF", segredo));
    }

    @Test void impressaoDigitalDeterministica() {
        String resultado = MercadoPagoWebhookDiagnostico.fingerprint("segredo_teste_123");
        assertEquals(12, resultado.length());
        assertTrue(resultado.matches("[0-9a-f]{12}"));
    }
}
