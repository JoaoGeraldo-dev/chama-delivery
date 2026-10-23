package com.chamadelivery.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/** Exclusivamente sandbox. Nunca conecta à API de produção. */
@Service
public class AsaasSandboxService {
    private final String apiKey;
    private final String webhookToken;
    private final RestClient client;
    public AsaasSandboxService(@Value("${chama.asaas.sandbox.api-key:${ASAAS_SANDBOX_API_KEY:}}") String apiKey,
                               @Value("${chama.asaas.webhook-token:${ASAAS_WEBHOOK_TOKEN:}}") String webhookToken) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.webhookToken = webhookToken == null ? "" : webhookToken.trim();
        this.client = RestClient.builder()
                .baseUrl("https://api-sandbox.asaas.com/v3")
                .defaultHeader("User-Agent", "ChamaDelivery-Sandbox/0.8")
                .defaultHeader("Accept", "application/json")
                .build();
    }
    public boolean habilitado() { return apiKey.startsWith("$aact_hmlg_") && webhookToken.length() >= 32; }
    public String webhookToken() { return webhookToken; }
    private void exigirConfig() {
        if(!habilitado()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Pix Sandbox não configurado. Escolha dinheiro ou cartão na entrega.");
    }
    @SuppressWarnings("unchecked")
    private Map<String,Object> body(Map<String,Object> body, String path) {
        exigirConfig();
        try {
            Map<String,Object> response = client.post().uri(path).header("access_token",apiKey)
                    .body(body).retrieve().body(Map.class);
            if (response == null || response.isEmpty()) throw new IllegalStateException("Resposta vazia do provedor");
            return response;
        } catch (RestClientResponseException exception) {
            // Não registrar chaves, CPF ou payload completo do provedor nos logs.
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "Provedor Pix Sandbox recusou a solicitação (HTTP " + exception.getStatusCode().value() + ")");
        } catch (Exception exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Não foi possível acessar o provedor Pix Sandbox");
        }
    }
    @SuppressWarnings("unchecked")
    public String cadastrarCliente(String nome, String email, String cpf) {
        Map<String,Object> result = body(Map.of("name",nome,"email",email,
            "cpfCnpj",cpf,"notificationDisabled",true),"/customers");
        Object id = result.get("id");
        if (!(id instanceof String val) || val.isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Provedor não retornou identificador do cliente");
        return val;
    }
    public String criarCobranca(String customer, BigDecimal total, Long pedidoId) {
        Map<String,Object> result = body(Map.of("customer",customer,"billingType","PIX",
            "value",total,"dueDate",LocalDate.now().plusDays(1).toString(),
            "description","Chama Delivery pedido #"+pedidoId,
            "externalReference","CHAMA-PEDIDO-"+pedidoId),"/payments");
        Object id=result.get("id");
        if (!(id instanceof String val) || val.isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Provedor não retornou identificador de cobrança");
        return val;
    }
    @SuppressWarnings("unchecked")
    public Map<String,Object> qrCode(String id) {
        exigirConfig();
        if (id == null || !id.matches("[A-Za-z0-9_\\-]{3,100}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Código de cobrança inválido");
        try {
            Map<String,Object> result=client.get().uri("/payments/{id}/pixQrCode", id)
                    .header("access_token",apiKey).retrieve().body(Map.class);
            if(result==null || !(result.get("payload") instanceof String))
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Provedor não retornou QR Code");
            return result;
        } catch (RestClientResponseException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Falha ao obter QR Code do provedor Sandbox");
        }
    }
}
