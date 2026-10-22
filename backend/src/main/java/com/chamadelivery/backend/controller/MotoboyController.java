package com.chamadelivery.backend.controller;

import com.chamadelivery.backend.dto.*;
import com.chamadelivery.backend.service.MotoboyService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/entregador")
public class MotoboyController {
    private final MotoboyService service;
    public MotoboyController(MotoboyService service) { this.service = service; }

    @GetMapping("/pedidos")
    public List<PedidoResponseDTO> meusPedidos(Authentication auth) {
        return service.minhasEntregas(auth.getName());
    }

    @PostMapping("/pedidos/{id}/confirmar-entrega")
    public PedidoResponseDTO confirmar(@PathVariable Long id, @RequestBody ConfirmarEntregaDTO dados,
                                       Authentication auth) {
        return service.confirmarEntrega(id, auth.getName(), dados);
    }
}
