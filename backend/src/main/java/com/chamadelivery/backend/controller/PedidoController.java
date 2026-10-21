package com.chamadelivery.backend.controller;

import com.chamadelivery.backend.dto.PedidoRequestDTO;
import com.chamadelivery.backend.dto.CheckoutRequestDTO;
import jakarta.validation.Valid;
import com.chamadelivery.backend.dto.PedidoResponseDTO;
import com.chamadelivery.backend.service.PedidoService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/pedidos")
public class PedidoController {
    private final PedidoService pedidoService;

    public PedidoController(PedidoService pedidoService){
        this.pedidoService = pedidoService;
    }

    @PostMapping
    public PedidoResponseDTO criar(@RequestBody PedidoRequestDTO dto, Authentication authentication){
        String email = authentication.getName();

        return pedidoService.criar(email, dto);
    }
    // Checkout local: calcula taxa no servidor e grava cópia do endereço no pedido.
    // Não processa pagamento: uso somente em desenvolvimento.
    @PostMapping("/checkout-teste")
    public PedidoResponseDTO checkoutTeste(@Valid @RequestBody CheckoutRequestDTO dto, Authentication authentication) {
        return pedidoService.checkoutTeste(authentication.getName(),dto);
    }
    @GetMapping
    public List<PedidoResponseDTO> listarMeusPedidos(Authentication authentication) {
        return pedidoService.listarMeusPedidos(authentication.getName());
    }

    @GetMapping("/{id}")
    public PedidoResponseDTO buscarPorId(@PathVariable Long id, Authentication authentication) {
        return pedidoService.buscarPorId(id, authentication.getName(),
                authentication.getAuthorities().stream()
                        .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")));
    }
}
