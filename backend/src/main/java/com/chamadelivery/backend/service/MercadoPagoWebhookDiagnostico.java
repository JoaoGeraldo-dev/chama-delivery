package com.chamadelivery.backend.service;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Diagnóstico somente quando MP_WEBHOOK_DIAGNOSTICO=true.
 * Compara a impressão digital da chave EFETIVA carregada pelo Spring com a
 * impressão digital calculada localmente no arquivo privado. Não revela a chave.
 */
@Component
public class MercadoPagoWebhookDiagnostico {
    private static final Logger log = LoggerFactory.getLogger(MercadoPagoWebhookDiagnostico.class);
    private final MercadoPagoApi api;
    private final boolean habilitado;

    public MercadoPagoWebhookDiagnostico(MercadoPagoApi api,
                                        @Value("${MP_WEBHOOK_DIAGNOSTICO:false}") boolean habilitado) {
        this.api = api;
        this.habilitado = habilitado;
    }

    @PostConstruct
    public void verificarChaveEfetiva() {
        if (!habilitado) return;
        String segredo = api.webhookSecret();
        if (segredo == null || segredo.isEmpty()) {
            log.warn("MP webhook config: CHAVE EFETIVA VAZIA");
            return;
        }
        boolean pareceMascara = segredo.matches("[\u2022\u25cf*.]+") || segredo.indexOf('\u2022') >= 0;
        log.info("MP webhook config: chave_efetiva_sha256_12={}, tamanho={}, mascara_suspeita={}, env_presente={}, sandbox={}",
                fingerprint(segredo), segredo.length(), pareceMascara,
                System.getenv("MP_WEBHOOK_SECRET") != null, api.sandbox());
    }

    static String fingerprint(String segredo) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha256.digest(segredo.getBytes(StandardCharsets.UTF_8))).substring(0, 12);
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 indisponível", ex);
        }
    }
}
