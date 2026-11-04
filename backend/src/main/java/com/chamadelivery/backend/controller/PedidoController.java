package com.chamadelivery.backend.controller;

import com.chamadelivery.backend.dto.PedidoRequestDTO;
import com.chamadelivery.backend.dto.CheckoutRequestDTO;
import jakarta.validation.Valid;
import com.chamadelivery.backend.dto.PedidoResponseDTO;
import com.chamadelivery.backend.service.PedidoService;
import org.springframework.security.core.Authentication;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/pedidos")
public class PedidoController {
    private final PedidoService pedidoService;
    private final boolean permitirLegado;
    private final boolean checkoutHabilitado;

    public PedidoController(PedidoService pedidoService,
                            @Value("${chama.legacy-test-checkout-enabled:false}") boolean permitirLegado,
                            @Value("${chama.checkout.enabled:true}") boolean checkoutHabilitado){
        this.pedidoService = pedidoService;
        this.permitirLegado = permitirLegado;
        this.checkoutHabilitado = checkoutHabilitado;
    }

    @PostMapping
    public PedidoResponseDTO criar(@RequestBody PedidoRequestDTO dto, Authentication authentication){
        exigirLegadoHabilitado();
        String email = authentication.getName();

        return pedidoService.criar(email, dto);
    }
    // Checkout local: calcula taxa no servidor e grava cópia do endereço no pedido.
    // Não processa pagamento: uso somente em desenvolvimento.
    @PostMapping("/checkout-teste")
    public PedidoResponseDTO checkoutTeste(@Valid @RequestBody CheckoutRequestDTO dto, Authentication authentication) {
        exigirLegadoHabilitado();
        return pedidoService.checkoutTeste(authentication.getName(),dto);
    }
    private void exigirLegadoHabilitado() {
        if (!permitirLegado)
            throw new ResponseStatusException(HttpStatus.GONE,
                "Endpoint de teste antigo desativado. Utilize /pedidos/checkout.");
    }
    // Checkout comercial ainda em homologação. Pix somente Sandbox se habilitado.
    @PostMapping("/checkout")
    public PedidoResponseDTO checkout(@Valid @RequestBody com.chamadelivery.backend.dto.CheckoutPagamentoDTO body,
                                     Authentication authentication) {
        if (!checkoutHabilitado)
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Loja em homologação: criação de pedidos desativada temporariamente.");
        return pedidoService.checkoutPagamento(authentication.getName(),body);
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
