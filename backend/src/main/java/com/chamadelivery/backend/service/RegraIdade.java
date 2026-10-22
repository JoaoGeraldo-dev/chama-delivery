package com.chamadelivery.backend.service;

import java.time.LocalDate;

/** Regras de data, sem depender do navegador ou do JWT. */
public final class RegraIdade {
    private RegraIdade() { }

    public static boolean nascimentoValido(LocalDate nascimento) {
        LocalDate hoje = LocalDate.now();
        return nascimento != null && !nascimento.isAfter(hoje)
                && !nascimento.isBefore(hoje.minusYears(120));
    }

    public static boolean maiorDeIdade(LocalDate nascimento) {
        return nascimentoValido(nascimento) && !nascimento.isAfter(LocalDate.now().minusYears(18));
    }
}
