package com.chamadelivery.backend.service;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import static org.junit.jupiter.api.Assertions.*;

class MercadoPagoWebhookValidatorTest {
    private final String secret="a_webhook_secret_used_only_in_unit_tests";
    private String signed(String paymentId,String requestId,String ts) throws Exception {
        String manifest="id:"+paymentId+";request-id:"+requestId+";ts:"+ts+";";
        Mac mac=Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
        return "ts="+ts+",v1="+HexFormat.of().formatHex(mac.doFinal(manifest.getBytes(StandardCharsets.UTF_8)));
    }
    @Test void aceitaOrderAlfanumerica() throws Exception {
        String id="ORDTST01KS5AJ6HTK2HRQ3XJ3C2JCKP9";
        String ts=String.valueOf(Instant.now().toEpochMilli());
        assertDoesNotThrow(() -> MercadoPagoWebhookValidator.validar(
                signed(id.toLowerCase(),"request_orders",ts),"request_orders",id,secret));
    }
    @Test void assinaturaValida() throws Exception {
        String ts=String.valueOf(Instant.now().toEpochMilli());
        assertDoesNotThrow(()->MercadoPagoWebhookValidator.validar(signed("123456","request_123",ts),"request_123","123456",secret));
    }
    @Test void naoAceitaIdTrocado() throws Exception {
        String ts=String.valueOf(Instant.now().toEpochMilli());
        String signature=signed("123456","request_123",ts);
        assertThrows(ResponseStatusException.class,()->MercadoPagoWebhookValidator.validar(signature,"request_123","55555",secret));
    }
    @Test void aceitaReenvioLegitimoDepoisDe48Horas() throws Exception {
        String ts=String.valueOf(Instant.now().minusSeconds(48*3600).toEpochMilli());
        String signature=signed("123456","request_123",ts);
        assertDoesNotThrow(()->MercadoPagoWebhookValidator.validar(signature,"request_123","123456",secret));
    }
    @Test void naoAceitaAssinaturaAntiga() throws Exception {
        String ts=String.valueOf(Instant.now().minusSeconds(8*24*3600).toEpochMilli());
        String signature=signed("123456","request_123",ts);
        assertThrows(ResponseStatusException.class,()->MercadoPagoWebhookValidator.validar(signature,"request_123","123456",secret));
    }
}
