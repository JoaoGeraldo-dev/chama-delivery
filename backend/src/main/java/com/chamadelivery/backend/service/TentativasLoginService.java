package com.chamadelivery.backend.service;

import org.springframework.stereotype.Service;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/** Limite básico anti-bruteforce por e-mail, por instância.
 * Em produção com múltiplas instâncias, substituir por Redis/WAF/limitador distribuído. */
@Service
public class TentativasLoginService {
    private static final int LIMITE = 7;
    private static final Duration JANELA = Duration.ofMinutes(15);
    private static final int MAX_CHAVES = 5000;
    private final ConcurrentHashMap<String, Falhas> historico = new ConcurrentHashMap<>();

    private static final class Falhas {
        private int tentativas;
        private Instant inicio = Instant.now();
    }

    public boolean bloqueado(String email) {
        Falhas item = historico.get(email);
        if (item == null) return false;
        synchronized (item) {
            if (Instant.now().isAfter(item.inicio.plus(JANELA))) {
                historico.remove(email, item);
                return false;
            }
            return item.tentativas >= LIMITE;
        }
    }
    public void registrarFalha(String email) {
        // Evita consumo ilimitado de memória por e-mails fabricados.
        if (!historico.containsKey(email) && historico.size() >= MAX_CHAVES) {
            historico.entrySet().removeIf(e -> Instant.now().isAfter(e.getValue().inicio.plus(JANELA)));
            if (historico.size() >= MAX_CHAVES) return;
        }
        Falhas item = historico.computeIfAbsent(email, k -> new Falhas());
        synchronized (item) {
            if (Instant.now().isAfter(item.inicio.plus(JANELA))) {
                item.inicio = Instant.now(); item.tentativas = 0;
            }
            item.tentativas++;
        }
    }
    public void limpar(String email) { historico.remove(email); }
}
