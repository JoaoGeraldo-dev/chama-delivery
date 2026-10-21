package com.chamadelivery.backend;

import com.chamadelivery.backend.service.EntregaTexto;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class EntregaTextoTest {
    @Test void removeAcentosECaixa() { assertEquals("sao jose",EntregaTexto.chave(" São José ")); }
    @Test void reduzEspacos() { assertEquals("vila nova",EntregaTexto.chave(" Vila   Nova ")); }
    @Test void comparaCaixa() { assertEquals("centro",EntregaTexto.chave("CENTRO")); }
    @Test void trataNulo() { assertEquals("",EntregaTexto.chave(null)); }
}
