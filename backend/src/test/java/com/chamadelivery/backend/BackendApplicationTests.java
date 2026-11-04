package com.chamadelivery.backend;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Teste de contexto é de INTEGRAÇÃO: só pode usar um banco descartável.
 * Sem CHAMA_TEST_DB_URL, o Maven roda os testes unitários normalmente e
 * este teste fica desabilitado (não tenta conectar à Aiven nem ao Wamp).
 */
@EnabledIfEnvironmentVariable(named = "CHAMA_TEST_DB_URL", matches = ".+/chama_delivery_teste(?:\\?.*)?")
@SpringBootTest
class BackendApplicationTests {

    @DynamicPropertySource
    static void apenasBancoDeTeste(DynamicPropertyRegistry registry) {
        String url = System.getenv("CHAMA_TEST_DB_URL");
        if (url == null || !url.matches("^jdbc:mysql://[^/]+/chama_delivery_teste(?:\\?.*)?$")) {
            throw new IllegalStateException("Use somente um MySQL descartável: chama_delivery_teste");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("CHAMA_TEST_DB_USER", "root"));
        registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("CHAMA_TEST_DB_PASSWORD", ""));
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("jwt.secret", () -> "segredo-temporario-de-teste-nunca-usar-em-producao-12345678901234567890");
        registry.add("chama.checkout.enabled", () -> "false");
    }

    @Test
    void contextLoads() {
        // O sucesso indica que o Spring inicializou com o banco descartável.
    }
}
