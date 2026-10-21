package com.chamadelivery.backend.service;

import java.text.Normalizer;
import java.util.Locale;

/** Normaliza bairro/cidade/UF para comparar valores sem depender de maiúsculas e acentos. */
public final class EntregaTexto {
    private EntregaTexto() {}
    public static String chave(String valor) {
        return Normalizer.normalize(valor == null ? "" : valor.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
