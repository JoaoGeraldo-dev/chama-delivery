package com.chamadelivery.backend.service;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

class MercadoPagoApiConfiguracaoTest {
    private MercadoPagoApi api(String token, String url, String secret,
                                boolean sandbox, String vendedor, boolean producao) {
        return new MercadoPagoApi(new JsonMapper(), token, url, secret,
                                  sandbox, vendedor, producao);
    }
    @Test void webhookSemSegredoNaoHabilitaPagamento() {
        assertFalse(api("APP_USR_TEST", "https://chama.example.com", "", true, "", false).configurado());
    }
    @Test void ambienteLocalNaoPodeSerCallbackPublico() {
        assertFalse(api("APP_USR_TEST", "https://localhost", "segredo", true, "", false).configurado());
        assertFalse(api("APP_USR_TEST", "https://127.0.0.1", "segredo", true, "", false).configurado());
    }
    @Test void testeComUrlHttpsPublicaPodeHabilitar() {
        assertTrue(api("APP_USR_TEST", "https://chama.example.com", "segredo", true, "", false).configurado());
    }
    @Test void producaoExigeAtivacaoExplicitaEVendedor() {
        assertFalse(api("APP_USR_REAL", "https://chama.example.com", "segredo", false, "123", false).configurado());
        assertFalse(api("APP_USR_REAL", "https://chama.example.com", "segredo", false, "", true).configurado());
        assertTrue(api("APP_USR_REAL", "https://chama.example.com", "segredo", false, "123", true).configurado());
    }
}
