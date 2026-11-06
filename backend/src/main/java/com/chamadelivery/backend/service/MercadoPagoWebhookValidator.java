package com.chamadelivery.backend.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;

/** Assinatura conforme documentação Webhooks Mercado Pago (HMAC-SHA256). */
public final class MercadoPagoWebhookValidator {
    private MercadoPagoWebhookValidator() {}
    public static void validar(String signature, String requestId, String dataId, String secret) {
        if (secret==null || secret.isBlank() || signature==null || requestId==null || requestId.isBlank() ||
            dataId==null || !dataId.matches("[A-Za-z0-9_-]{1,100}")) negar();
        String ts=null, hash=null;
        for (String part:signature.split(",")) {
            String[] pair=part.trim().split("=",2);
            if (pair.length==2 && pair[0].equals("ts")) ts=pair[1];
            if (pair.length==2 && pair[0].equals("v1")) hash=pair[1];
        }
        if (ts==null || hash==null || !ts.matches("\\d{10,16}") || !hash.matches("[0-9a-fA-F]{64}")) negar();
        // O Mercado Pago pode reenviar uma notificação após 15 min, 48 h ou 96 h.
        // A janela de 7 dias permite essas tentativas. O corpo NUNCA confirma um
        // pagamento: após o HMAC, sempre consultamos a order no provedor por GET.
        try {
            long timestamp=Long.parseLong(ts);
            if (Math.abs(Instant.now().toEpochMilli()-timestamp)>7L*24*60*60_000L) negar();
            String manifest="id:"+dataId.toLowerCase(Locale.ROOT)+";request-id:"+requestId+";ts:"+ts+";";
            Mac mac=Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
            byte[] expected=mac.doFinal(manifest.getBytes(StandardCharsets.UTF_8));
            if (!MessageDigest.isEqual(expected,HexFormat.of().parseHex(hash))) negar();
        } catch (ResponseStatusException e) { throw e; }
        catch(Exception e) { negar(); }
    }
    private static void negar() {throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Webhook não autenticado");}
}
