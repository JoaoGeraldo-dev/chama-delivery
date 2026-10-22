package com.chamadelivery.backend.model;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;

/**
 * A marcação explícita do produto tem prioridade.
 * Produtos legados sem marcação são restritos, exceto categorias claramente sem álcool.
 * Categorias desconhecidas (inclusive combos) permanecem restritas por segurança.
 */
public final class ClassificacaoEtaria {
    private static final Set<String> CATEGORIAS_SEM_ALCOOL = Set.of(
            "refrigerantes", "refrigerante", "sucos", "suco",
            "aguas", "agua", "energeticos", "energetico",
            "isotonicos", "isotonico", "chas", "cha", "cafes", "cafe", "gelo");

    private ClassificacaoEtaria() { }

    public static boolean restrito(Boolean alcoolico, String nomeCategoria) {
        if (alcoolico != null) return alcoolico;
        if (nomeCategoria == null || nomeCategoria.isBlank()) return true;
        String normalizado = Normalizer.normalize(nomeCategoria.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT);
        return !CATEGORIAS_SEM_ALCOOL.contains(normalizado);
    }
}
