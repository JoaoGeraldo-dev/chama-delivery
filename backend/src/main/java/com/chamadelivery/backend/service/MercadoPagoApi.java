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
        this.mapper=mapper; this.accessToken=accessToken; this.baseUrl=baseUrl;
        this.webhookSecret=webhookSecret; this.sandbox=sandbox; this.collectorId=collectorId;
        this.productionEnabled=productionEnabled;
    }
    public boolean configurado() {
        return !accessToken.isBlank() && !webhookSecret.isBlank() &&
                baseUrl.startsWith("https://") && !baseUrl.endsWith("/") &&
                (sandbox || (productionEnabled && !collectorId.isBlank()));
    }
    public String urlPublica() { return baseUrl; }
    public boolean sandbox() { return sandbox; }
    public String webhookSecret() { return webhookSecret; }
    public String collectorId() { return collectorId; }

    public JsonNode criarPreferencia(Map<String,Object> payload, String idempotencyKey) {
        return chamar("POST", "/checkout/preferences", payload, idempotencyKey);
    }
    public JsonNode consultarPagamento(String paymentId) {
        if (paymentId==null || !paymentId.matches("[0-9]{1,30}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Identificador de pagamento inválido");
        return chamar("GET", "/v1/payments/"+paymentId, null, null);
    }
    public JsonNode pesquisarPorPedido(Long pedidoId) {
        if (pedidoId==null || pedidoId<1) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Pedido inválido");
        return chamar("GET", "/v1/payments/search?external_reference=CHAMA-MP-"+pedidoId+"&limit=20",null,null);
    }
    public JsonNode reembolsar(String paymentId, String idempotencyKey) {
        if (paymentId==null || !paymentId.matches("[0-9]{1,30}"))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Pagamento não identificado");
        return chamar("POST", "/v1/payments/"+paymentId+"/refunds", Map.of(), idempotencyKey);
    }
    private JsonNode chamar(String metodo, String path, Object payload, String key) {
        if (!configurado()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Mercado Pago ainda não configurado");
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(BASE+path))
                    .timeout(Duration.ofSeconds(18))
                    .header("Authorization", "Bearer " + accessToken)
                    .header("Accept", "application/json");
            if (key != null) b.header("X-Idempotency-Key", key);
            if ("POST".equals(metodo)) b.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload)));
            else b.GET();
            HttpResponse<String> r=http.send(b.build(),HttpResponse.BodyHandlers.ofString());
            if (r.statusCode()<200 || r.statusCode()>=300)
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Mercado Pago recusou a operação (HTTP " + r.statusCode() + ")");
            return mapper.readTree(r.body());
        } catch (ResponseStatusException e) { throw e; }
        catch (Exception e) {
            // NÃO incluir payloads ou credenciais em logs/exceções.
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Não foi possível comunicar com o Mercado Pago");
        }
    }
}
