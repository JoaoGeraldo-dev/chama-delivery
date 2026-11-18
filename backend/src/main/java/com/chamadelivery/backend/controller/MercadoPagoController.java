package com.chamadelivery.backend.controller;

import com.chamadelivery.backend.dto.CheckoutPagamentoDTO;
import com.chamadelivery.backend.service.MercadoPagoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;

@RestController
public class MercadoPagoController {
    private final MercadoPagoService service;
    private final com.chamadelivery.backend.service.MercadoPagoPixService pix;
    public MercadoPagoController(MercadoPagoService service, com.chamadelivery.backend.service.MercadoPagoPixService pix) {
        this.service = service; this.pix = pix;
    }

    @PostMapping("/pedidos/checkout-mercadopago")
    public Map<String,Object> criar(@Valid @RequestBody CheckoutPagamentoDTO checkout,
                                    Authentication authentication) {
        return service.checkout(authentication.getName(), checkout);
    }
    @PostMapping("/pedidos/checkout-mercadopago-pix")
    public Map<String,Object> criarPix(@Valid @RequestBody CheckoutPagamentoDTO checkout,
                                       Authentication authentication) {
        return pix.criar(authentication.getName(), checkout);
    }
    @GetMapping("/pedidos/{id}/mercadopago-pix")
    public Map<String,Object> recuperarPix(@PathVariable Long id, Authentication authentication) {
        return pix.recuperar(id, authentication.getName());
    }
    @GetMapping("/pedidos/{id}/mercadopago")
    public Map<String,Object> retomar(@PathVariable Long id, Authentication authentication) {
        return service.retomar(id, authentication.getName());
    }
    @PostMapping("/pedidos/{id}/mercadopago/consultar")
    public Map<String,String> consultar(@PathVariable Long id, Authentication authentication) {
        return service.consultar(id, authentication.getName(), false);
    }
    @PostMapping("/admin/pedidos/{id}/mercadopago/consultar")
    public Map<String,String> consultarAdmin(@PathVariable Long id, Authentication authentication) {
        return service.consultar(id, authentication.getName(), true);
    }

    @PostMapping("/webhooks/mercadopago")
    public Map<String,String> evento(
            @RequestHeader(value="x-signature", required=false) String signature,
            @RequestHeader(value="x-request-id", required=false) String requestId,
            @RequestParam(value="data.id", required=false) String dataId,
            @RequestParam(value="type", required=false) String queryType,
            @RequestBody(required=false) Map<String,Object> body) {
        if (body == null || dataId == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Notificação inválida");
        Object type = body.get("type");
        if (!("order".equals(type) || "payment".equals(type)) ||
                (queryType != null && !queryType.equals(type)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tipo de notificação inválido");
        Object raw = body.get("data");
        if (!(raw instanceof Map<?,?> data) || !dataId.equals(String.valueOf(data.get("id"))))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Notificação inconsistente");
        // Signature da query é verificada antes de GET autenticado na API do Mercado Pago.
        service.receberWebhook((String)type, signature, requestId, dataId);
        return Map.of("status", "ok");
    }

    @PostMapping("/admin/pedidos/{id}/reembolso-mercadopago")
    public Map<String,String> reembolsar(@PathVariable Long id) {
        return service.reembolsar(id);
    }
}
