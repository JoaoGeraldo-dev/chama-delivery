package com.chamadelivery.backend;

import com.chamadelivery.backend.service.RegraIdade;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class RegraIdadeTest {
    @Test void aniversarioDeDezoitoAnos() {
        assertTrue(RegraIdade.maiorDeIdade(LocalDate.now().minusYears(18)));
        assertFalse(RegraIdade.maiorDeIdade(LocalDate.now().minusYears(18).plusDays(1)));
    }

    @Test void menorPodeTerDataValida() {
        assertTrue(RegraIdade.nascimentoValido(LocalDate.now().minusYears(14)));
        assertFalse(RegraIdade.maiorDeIdade(LocalDate.now().minusYears(14)));
    }

    @Test void nascimentoFuturoInvalido() {
        assertFalse(RegraIdade.nascimentoValido(LocalDate.now().plusDays(1)));
        assertFalse(RegraIdade.nascimentoValido(null));
    }
}
