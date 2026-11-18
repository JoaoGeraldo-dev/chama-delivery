package com.chamadelivery.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Validação das assinaturas HMAC-SHA256 de webhooks do Mercado Pago.
 *
 * O manifest utiliza data.id da QUERY exatamente como recebido.
 * Eventos de Order com ID alfanumérico podem vir assinados preservando
 * letras maiúsculas (confirmado pelo diagnóstico do simulador).
 * Para manter compatibilidade com assinaturas normalizadas, também validamos
 * o mesmo ID em minúsculas, porém apenas se HMAC-SHA256 corresponder.
 * O par request-id é omitido quando o cabeçalho não é enviado.
 *
 * ts pode chegar como segundos (10 dígitos) ou milissegundos (13 dígitos).
 * Preservamos o texto original de ts no manifest e convertemos a unidade
 * APENAS para conferir a antiguidade da notificação.
 */
public final class MercadoPagoWebhookValidator {
    private static final Logger log = LoggerFactory.getLogger(MercadoPagoWebhookValidator.class);
    private static final long MAX_AGE_MILLIS = 7L * 24 * 60 * 60 * 1_000;

    private MercadoPagoWebhookValidator() { }

    public static void validar(String signature, String requestId, String dataId, String secret) {
        if (secret == null || secret.isBlank()) negar("segredo_nao_configurado");
        if (signature == null || signature.isBlank()) negar("x_signature_ausente");
        if (dataId == null || !dataId.matches("[A-Za-z0-9_-]{1,100}"))
            negar("data_id_invalido");

        String ts = null;
        String hash = null;
        for (String part : signature.split(",")) {
            String[] pair = part.trim().split("=", 2);
            if (pair.length == 2 && pair[0].equals("ts")) ts = pair[1];
            if (pair.length == 2 && pair[0].equals("v1")) hash = pair[1];
        }
        if (ts == null || !ts.matches("(?:\\d{10}|\\d{13})"))
            negar("timestamp_ausente_ou_formato_invalido");
        if (hash == null || !hash.matches("[0-9a-fA-F]{64}"))
            negar("v1_ausente_ou_formato_invalido");

        try {
            long recebido = Long.parseLong(ts);
            long timestampMillis = ts.length() == 10
                    ? Math.multiplyExact(recebido, 1_000L)
                    : recebido;
            if (Math.abs(Instant.now().toEpochMilli() - timestampMillis) > MAX_AGE_MILLIS)
                negar("timestamp_fora_da_janela");

            // Preservar o data.id literal da query é essencial: o Mercado Pago
            // pode assinar uma Order alfanumérica com letras maiúsculas.
            // O diagnóstico anterior confirmou exatamente esta variante.
            StringBuilder sufixo = new StringBuilder();
            if (requestId != null && !requestId.isEmpty())
                sufixo.append("request-id:").append(requestId).append(';');
            sufixo.append("ts:").append(ts).append(';');

            byte[] recebidoHash = HexFormat.of().parseHex(hash);
            String idMinusculo = dataId.toLowerCase(Locale.ROOT);
            byte[] esperadoLiteral = assinar("id:" + dataId + ";" + sufixo, secret);
            boolean validoLiteral = MessageDigest.isEqual(esperadoLiteral, recebidoHash);

            // Compatibilidade estrita: só aceitar o ID em minúsculas se outra
            // assinatura HMAC, calculada com a mesma chave, realmente conferir.
            // Nenhuma comparação de texto, bypass ou HTTP 200 incondicional.
            boolean validoMinusculo = false;
            if (!dataId.equals(idMinusculo)) {
                byte[] esperadoMinusculo = assinar("id:" + idMinusculo + ";" + sufixo, secret);
                validoMinusculo = MessageDigest.isEqual(esperadoMinusculo, recebidoHash);
            }

            if (!validoLiteral && !validoMinusculo) {
                // Diagnóstico passivo: identifica possíveis divergências de formato,
                // mas NUNCA aceita uma assinatura que não validou no formato oficial.
                if ("true".equalsIgnoreCase(System.getenv("MP_WEBHOOK_DIAGNOSTICO"))) {
                    log.warn("MP webhook HMAC: request_id_presente={}, id_contem_maiusculas={}, ts_digitos={}, hipotese={}",
                            requestId != null && !requestId.isEmpty(),
                            !dataId.equals(dataId.toLowerCase(Locale.ROOT)),
                            ts.length(),
                            diagnosticarVariante(dataId, requestId, ts, secret, recebidoHash));
                }
                negar("hmac_divergente");
            }
            if (validoLiteral && !dataId.equals(idMinusculo)
                    && "true".equalsIgnoreCase(System.getenv("MP_WEBHOOK_DIAGNOSTICO"))) {
                log.info("MP webhook HMAC autenticado: id_original_assinado");
            }
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            negar("falha_interna_de_validacao");
        }
    }

    // Utilizado pelos testes com vetores independentes do código de montagem do manifest.
    static String calcularHmacHex(String manifest, String segredo) throws Exception {
        return HexFormat.of().formatHex(assinar(manifest, segredo));
    }

    private static byte[] assinar(String manifest, String segredo) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return mac.doFinal(manifest.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Apenas diagnóstico. Nenhuma variante é aceita: uma divergência continua 401.
     * Nenhum cabeçalho, data ID, segredo, manifest ou HMAC é impresso.
     */
    private static String diagnosticarVariante(String dataId, String requestId, String ts,
                                               String secret, byte[] hashRecebido) {
        try {
            String idMinusculo = dataId.toLowerCase(Locale.ROOT);
            String req = requestId == null ? "" : requestId;
            String termoReq = req.isEmpty() ? "" : "request-id:" + req + ";";
            if (!req.isEmpty() && MessageDigest.isEqual(hashRecebido,
                    assinar("id:" + idMinusculo + ";ts:" + ts + ";", secret))) {
                return "request_id_omitido";
            }
            if (MessageDigest.isEqual(hashRecebido,
                    assinar(termoReq + "ts:" + ts + ";", secret))) {
                return "id_omitido";
            }
            if (!req.isEmpty() && !req.equals(req.strip()) && MessageDigest.isEqual(hashRecebido,
                    assinar("id:" + idMinusculo + ";request-id:" + req.strip() + ";ts:" + ts + ";", secret))) {
                return "request_id_com_espacos";
            }
        } catch (Exception ignored) {
            // A resposta nunca é modificada pelos diagnósticos.
        }
        return "nenhuma_variante_conhecida";
    }

    private static void negar(String motivo) {
        // Nunca registrar assinatura, segredo, identificadores ou o manifest nos logs.
        log.warn("Mercado Pago webhook rejeitado: {}", motivo);
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Webhook não autenticado");
    }
}
