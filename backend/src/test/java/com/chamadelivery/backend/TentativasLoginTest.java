package com.chamadelivery.backend;

import com.chamadelivery.backend.service.TentativasLoginService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TentativasLoginTest {
    @Test void bloqueiaAposSeteFalhasELimpaComSucesso() {
        TentativasLoginService limitador=new TentativasLoginService();
        String email="teste@exemplo.com";
        for(int i=0;i<6;i++){limitador.registrarFalha(email);assertFalse(limitador.bloqueado(email));}
        limitador.registrarFalha(email);
        assertTrue(limitador.bloqueado(email));
        limitador.limpar(email);
        assertFalse(limitador.bloqueado(email));
    }
}
