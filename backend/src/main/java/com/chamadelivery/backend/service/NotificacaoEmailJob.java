package com.chamadelivery.backend.service;

import com.chamadelivery.backend.model.NotificacaoCliente;
import com.chamadelivery.backend.model.StatusEmailNotificacao;
import com.chamadelivery.backend.repository.NotificacaoClienteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

/**
 * Caixa de saída simples, persistida em MySQL. Um e-mail falho não desfaz o pedido.
 * Para homologação local, só é instanciada com CHAMA_NOTIFICACOES_EMAIL_HABILITADO=true.
 * A idempotência do provedor previne duplicações nas tentativas de envio.
 */
@Component
@ConditionalOnProperty(name = "chama.notificacoes.email.enabled", havingValue = "true")
public class NotificacaoEmailJob {
    private static final Logger log = LoggerFactory.getLogger(NotificacaoEmailJob.class);
    private static final List<StatusEmailNotificacao> PENDENTES =
            List.of(StatusEmailNotificacao.PENDENTE, StatusEmailNotificacao.FALHOU);

    private final NotificacaoClienteRepository notificacoes;
    private final String apiKey;
    private final String remetente;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public NotificacaoEmailJob(NotificacaoClienteRepository notificacoes,
                              @Value("${chama.notificacoes.email.resend-api-key:}") String apiKey,
                              @Value("${chama.notificacoes.email.remetente:}") String remetente) {
        this.notificacoes = notificacoes;
        this.apiKey = apiKey;
        this.remetente = remetente;
    }

    @Scheduled(initialDelayString = "${chama.notificacoes.email.inicio-ms:15000}",
               fixedDelayString = "${chama.notificacoes.email.intervalo-ms:30000}")
    public void enviarPendentes() {
        if (apiKey.isBlank() || remetente.isBlank()) return;
        List<Long> ids = notificacoes.proximosEmails(PENDENTES, 3, PageRequest.of(0, 20));
        for (Long id : ids) {
            if (notificacoes.reservarEmail(id, StatusEmailNotificacao.EM_ENVIO, PENDENTES, 3) != 1) continue;
            boolean enviado = false;
            try {
                NotificacaoCliente n = notificacoes.buscarParaEmail(id).orElseThrow();
                String destino = n.getUsuario().getEmail();
                String mensagem = "Olá!\n\n" + n.getMensagem() +
                        "\n\nAcompanhe seu pedido em Meus pedidos no Chama Delivery.\n\nEquipe Chama Delivery";
                String payload = "{\"from\":\"" + esc(remetente) + "\",\"to\":[\"" + esc(destino)
                        + "\"],\"subject\":\"" + esc("Chama Delivery | " + n.getTitulo())
                        + "\",\"text\":\"" + esc(mensagem) + "\"}";
                HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.resend.com/emails"))
                        .header("Authorization", "Bearer " + apiKey)
                        .header("Content-Type", "application/json")
                        .header("Idempotency-Key", "chama-notificacao-" + id)
                        .timeout(Duration.ofSeconds(10))
                        .POST(HttpRequest.BodyPublishers.ofString(payload))
                        .build();
                HttpResponse<Void> resposta = http.send(request, HttpResponse.BodyHandlers.discarding());
                enviado = resposta.statusCode() >= 200 && resposta.statusCode() < 300;
                if (!enviado) log.warn("Resend recusou notificacao #{} (HTTP {})", id, resposta.statusCode());
            } catch (Exception ex) {
                // Nunca registrar token, destinatário, mensagem nem resposta HTTP com dados pessoais.
                log.warn("Não foi possível enviar e-mail de notificação #{} (tentativa limitada)", id);
            } finally {
                notificacoes.finalizarEmail(id, enviado ? StatusEmailNotificacao.ENVIADO :
                        StatusEmailNotificacao.FALHOU, StatusEmailNotificacao.EM_ENVIO);
            }
        }
    }

    private static String esc(String texto) {
        return texto.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r");
    }
}
