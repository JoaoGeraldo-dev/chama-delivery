package com.chamadelivery.backend.controller;

import com.chamadelivery.backend.dto.PedidoRequestDTO;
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

    @GetMapping
    public List<PedidoResponseDTO> listarMeusPedidos(Authentication authentication){
        String email = authentication.getName();

        return pedidoService.listarMeusPedidos(email);
    }

}

