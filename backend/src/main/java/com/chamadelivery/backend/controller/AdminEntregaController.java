package com.chamadelivery.backend.controller;

import com.chamadelivery.backend.dto.*;
import com.chamadelivery.backend.service.EntregaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/admin/entrega/zonas")
public class AdminEntregaController {
    private final EntregaService service;
    public AdminEntregaController(EntregaService service) { this.service=service; }
    @GetMapping public List<ZonaEntregaResponseDTO> listar() { return service.todasZonas(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public ZonaEntregaResponseDTO criar(@Valid @RequestBody ZonaEntregaRequestDTO body) { return service.criarZona(body); }
    @PutMapping("/{id}") public ZonaEntregaResponseDTO alterar(@PathVariable Long id,@Valid @RequestBody ZonaEntregaRequestDTO body) {
        return service.editarZona(id,body);
    }
}
