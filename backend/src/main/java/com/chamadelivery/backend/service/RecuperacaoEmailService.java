package com.chamadelivery.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Service
public class RecuperacaoEmailService {
    private static final Logger log = LoggerFactory.getLogger(RecuperacaoEmailService.class);
    private final String resendKey;
    private final String remetente;

    public RecuperacaoEmailService(@Value("${chama.recuperacao.resend-api-key:}") String resendKey,
                                  @Value("${chama.recuperacao.email-remetente:}") String remetente) {
        this.resendKey = resendKey;
        this.remetente = remetente;
    }

    public boolean configurado() { return !resendKey.isBlank() && !remetente.isBlank(); }

    // Exceção não verificada: a transação de recuperação deve reverter se o envio falhar.
    public static class FalhaEnvio extends RuntimeException {
        public FalhaEnvio() { super("Falha ao enviar e-mail de recuperação"); }
    }

    public void enviar(String destino, String link) {
        String corpo = "Use este link uma única vez, em até 20 minutos, para redefinir sua senha do Chama Delivery: "
                + link + "\n\nSe não solicitou, ignore.\n";
        String payload = "{\"from\":\"" + escapar(remetente) + "\",\"to\":[\"" + escapar(destino)
                + "\"],\"subject\":\"Recuperar acesso - Chama Delivery\",\"text\":\"" + escapar(corpo) + "\"}";
        try (HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.resend.com/emails"))
                    .timeout(Duration.ofSeconds(8))
                    .header("Authorization", "Bearer " + resendKey)
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "ChamaDelivery/0.9.4")
                    .POST(HttpRequest.BodyPublishers.ofString(payload)).build();
            HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("Resend recusou e-mail de recuperação (HTTP {})", response.statusCode());
                throw new FalhaEnvio();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Envio de e-mail de recuperação interrompido");
            throw new FalhaEnvio();
        } catch (FalhaEnvio e) { throw e; }
        catch (Exception e) {
            // Nunca registrar API key, endereço, link, token ou corpo da resposta.
            log.warn("Falha de comunicação com o provedor de recuperação");
            throw new FalhaEnvio();
        }
    }

    private static String escapar(String texto) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (c == '\\' || c == '"') result.append('\\').append(c);
            else if (c < 32) result.append(String.format("\\u%04x", (int)c));
            else result.append(c);
        }
        return result.toString();
    }
}
