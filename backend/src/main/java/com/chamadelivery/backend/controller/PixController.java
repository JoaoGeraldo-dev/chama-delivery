package com.chamadelivery.backend.controller;

import com.chamadelivery.backend.dto.*;
import com.chamadelivery.backend.service.PixPagamentoService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
public class PixController {
    private final PixPagamentoService pix;
    public PixController(PixPagamentoService pix) {this.pix=pix;}
    @GetMapping("/pagamentos/configuracao")
    public Map<String,Boolean> configuracao() {
        return Map.of("pixSandboxHabilitado",pix.sandboxHabilitado());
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
