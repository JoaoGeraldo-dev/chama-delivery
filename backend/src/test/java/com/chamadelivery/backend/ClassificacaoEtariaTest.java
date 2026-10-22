package com.chamadelivery.backend;

import com.chamadelivery.backend.model.ClassificacaoEtaria;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClassificacaoEtariaTest {
    @Test void categoriaLegadaSemAlcool() {
        assertFalse(ClassificacaoEtaria.restrito(null, "Refrigerantes"));
        assertFalse(ClassificacaoEtaria.restrito(null, "Águas"));
        assertFalse(ClassificacaoEtaria.restrito(null, "Sucos"));
    }

    @Test void categoriaDesconhecidaRestrita() {
        assertTrue(ClassificacaoEtaria.restrito(null, "Combos"));
        assertTrue(ClassificacaoEtaria.restrito(null, "Cervejas"));
        assertTrue(ClassificacaoEtaria.restrito(null, null));
    }

    @Test void classificacaoExplicitaPrevalece() {
        assertFalse(ClassificacaoEtaria.restrito(false, "Cervejas"));
        assertTrue(ClassificacaoEtaria.restrito(true, "Refrigerantes"));
    }
}
