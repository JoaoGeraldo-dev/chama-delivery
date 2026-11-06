package com.chamadelivery.backend.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/** Cliente HTTP do Mercado Pago. NUNCA envia Access Token para o frontend. */
@Service
public class MercadoPagoApi {
    private static final String BASE = "https://api.mercadopago.com";
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private final JsonMapper mapper;
    private final String accessToken;
    private final String baseUrl;
    private final boolean sandbox;
    private final String webhookSecret;
    private final String collectorId;
    private final boolean productionEnabled;

    public MercadoPagoApi(JsonMapper mapper,
                          @Value("${chama.mp.access-token:}") String accessToken,
                          @Value("${chama.mp.base-url:}") String baseUrl,
                          @Value("${chama.mp.webhook-secret:}") String webhookSecret,
                          @Value("${chama.mp.sandbox:true}") boolean sandbox,
                          @Value("${chama.mp.collector-id:}") String collectorId,
                          @Value("${chama.mp.production-enabled:false}") boolean productionEnabled) {
        this.mapper = mapper;
        this.accessToken = accessToken.strip();
        this.baseUrl = baseUrl.strip();
        this.webhookSecret = webhookSecret.strip();
        this.sandbox = sandbox;
        this.collectorId = collectorId.strip();
        this.productionEnabled = productionEnabled;
    }

    public boolean configurado() {
        try {
            URI uri = URI.create(baseUrl);
            String host = uri.getHost();
            return !accessToken.isBlank() && !webhookSecret.isBlank()
                    && "https".equalsIgnoreCase(uri.getScheme())
                    && host != null && host.contains(".")
                    && !host.equalsIgnoreCase("localhost")
                    && !host.endsWith(".localhost")
                    && !host.matches("[0-9.]+")
                    && uri.getUserInfo() == null && uri.getQuery() == null && uri.getFragment() == null
                    && (uri.getPort() == -1 || uri.getPort() == 443)
                    && (uri.getPath() == null || uri.getPath().isEmpty())
                    && !baseUrl.endsWith("/")
                    && (sandbox || (productionEnabled && !collectorId.isBlank()));
        } catch (Exception ex) { return false; }
    }
    public String urlPublica() { return baseUrl; }
    public boolean sandbox() { return sandbox; }
    public String webhookSecret() { return webhookSecret; }
    public String collectorId() { return collectorId; }

    public JsonNode criarOrder(Map<String, Object> payload, String idempotencyKey) {
        return chamar("POST", "/v1/orders", payload, idempotencyKey);
    }

    public JsonNode consultarOrder(String orderId) {
        validarOrderId(orderId);
        return chamar("GET", "/v1/orders/" + orderId, null, null);
    }

    public JsonNode cancelarOrder(String orderId, String idempotencyKey) {
        validarOrderId(orderId);
        return chamar("POST", "/v1/orders/" + orderId + "/cancel", Map.of(), idempotencyKey);
    }

    public JsonNode reembolsarOrder(String orderId, String idempotencyKey) {
        validarOrderId(orderId);
        return chamar("POST", "/v1/orders/" + orderId + "/refund", Map.of(), idempotencyKey);
    }

    public static void validarOrderId(String orderId) {
        if (orderId == null || !orderId.matches("[A-Za-z0-9_-]{1,100}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ID da order inválido");
    }

    // Compatibilidade com pedidos do Checkout Pro/Preferences anteriores à migração.
    public JsonNode consultarPagamento(String paymentId) {
        if (paymentId == null || !paymentId.matches("[0-9]{1,30}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Identificador de pagamento inválido");
        return chamar("GET", "/v1/payments/" + paymentId, null, null);
    }
    public JsonNode pesquisarPorPedido(Long pedidoId) {
        if (pedidoId == null || pedidoId < 1)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Pedido inválido");
        return chamar("GET", "/v1/payments/search?external_reference=CHAMA-MP-" + pedidoId + "&limit=20", null, null);
    }
    public JsonNode reembolsarPagamentoLegado(String paymentId, String idempotencyKey) {
        if (paymentId == null || !paymentId.matches("[0-9]{1,30}"))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Pagamento não identificado");
        return chamar("POST", "/v1/payments/" + paymentId + "/refunds", Map.of(), idempotencyKey);
    }

    private JsonNode chamar(String metodo, String path, Object payload, String key) {
        if (!configurado())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Mercado Pago ainda não configurado");
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(BASE + path))
                    .timeout(Duration.ofSeconds(18))
                    .header("Authorization", "Bearer " + accessToken)
                    .header("Accept", "application/json");
            if (key != null) request.header("X-Idempotency-Key", key);
            if ("POST".equals(metodo)) {
                request.header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload)));
            } else request.GET();
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300)
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Mercado Pago recusou a operação (HTTP " + response.statusCode() + ")");
            return mapper.readTree(response.body());
        } catch (ResponseStatusException ex) { throw ex; }
        catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Comunicação com Mercado Pago interrompida");
        } catch (Exception ex) {
            // Não expor corpos, credenciais nem dados pessoais em logs/respostas.
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Não foi possível comunicar com o Mercado Pago");
        }
    }
}
