package com.chamadelivery.backend.controller;

import com.chamadelivery.backend.dto.*;
import com.chamadelivery.backend.service.EntregaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/entrega")
public class EntregaController {
    private final EntregaService service;
    public EntregaController(EntregaService service) { this.service=service; }
    @GetMapping("/zonas") public List<ZonaEntregaResponseDTO> listarZonas() { return service.zonasAtivas(); }
    @GetMapping("/cotacao") public ResponseEntity<CotacaoFreteDTO> cotar(@RequestParam Long enderecoId,Authentication auth) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.cotarEndereco(auth.getName(),enderecoId));
    }
}
