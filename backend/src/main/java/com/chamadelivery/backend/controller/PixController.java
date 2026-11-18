package com.chamadelivery.backend.controller;

import com.chamadelivery.backend.dto.*;
import com.chamadelivery.backend.service.PixPagamentoService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;

@RestController
public class PixController {
    private final PixPagamentoService pix;
    private final com.chamadelivery.backend.service.MercadoPagoService mp;
    private final boolean checkoutHabilitado;
    private final com.chamadelivery.backend.service.MercadoPagoPixService mpPix;
    public PixController(PixPagamentoService pix,
                         com.chamadelivery.backend.service.MercadoPagoService mp,
                         com.chamadelivery.backend.service.MercadoPagoPixService mpPix,
                         @Value("${chama.checkout.enabled:true}") boolean checkoutHabilitado) {
        this.mp=mp;
        this.mpPix=mpPix;
        this.pix=pix;
        this.checkoutHabilitado=checkoutHabilitado;
    }
    @GetMapping("/pagamentos/configuracao")
    public Map<String,Boolean> configuracao() {
        return Map.of("pixSandboxHabilitado",pix.sandboxHabilitado(),
                "checkoutHabilitado",checkoutHabilitado,
                "mercadoPagoHabilitado",mp.disponivel(),
                "mercadoPagoTeste",mp.emTeste(),
                "mercadoPagoPixHabilitado",mpPix.disponivel());
    }
    @PostMapping("/pedidos/{id}/pix")
    public PixResponseDTO iniciar(@PathVariable Long id, @Valid @RequestBody PixRequestDTO body,
                                  Authentication authentication) {
        return pix.iniciar(id,authentication.getName(),body.cpfPagador());
    }
    @PostMapping("/webhooks/asaas")
    public Map<String,String> webhook(@RequestHeader(value="asaas-access-token",required=false) String token,
                                       @RequestBody Map<String,Object> event) {
        pix.processarWebhook(token,event);
        return Map.of("status","ok");
    }
}
