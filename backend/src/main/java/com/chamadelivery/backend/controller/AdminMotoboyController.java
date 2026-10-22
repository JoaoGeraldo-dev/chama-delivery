package com.chamadelivery.backend.controller;

import com.chamadelivery.backend.dto.*;
import com.chamadelivery.backend.service.MotoboyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/admin/motoboys")
public class AdminMotoboyController {
    private final MotoboyService service;
    public AdminMotoboyController(MotoboyService service) { this.service = service; }
    @GetMapping public List<EntregadorResponseDTO> listar() { return service.listar(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public EntregadorResponseDTO cadastrar(@Valid @RequestBody EntregadorCadastroDTO dados) {
        return service.cadastrar(dados);
    }
    @PutMapping("/pedidos/{id}")
    public PedidoResponseDTO atribuir(@PathVariable Long id, @Valid @RequestBody AtribuirEntregadorDTO dados) {
        return service.atribuir(id, dados.entregadorId());
    }
}
