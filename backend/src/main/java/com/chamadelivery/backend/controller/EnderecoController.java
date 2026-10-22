package com.chamadelivery.backend.controller;

import com.chamadelivery.backend.dto.EnderecoRequestDTO;
import com.chamadelivery.backend.dto.EnderecoResponseDTO;
import com.chamadelivery.backend.service.EntregaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/enderecos")
public class EnderecoController {
    private final EntregaService service;
    public EnderecoController(EntregaService service) { this.service=service; }
    // Nunca permitir cache de endereços privados no navegador ou em proxies.
    @GetMapping public ResponseEntity<List<EnderecoResponseDTO>> listar(Authentication auth) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.meusEnderecos(auth.getName()));
    }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public EnderecoResponseDTO cadastrar(@Valid @RequestBody EnderecoRequestDTO body, Authentication auth) {
        return service.criarEndereco(auth.getName(),body);
    }
    @PutMapping("/{id}") public EnderecoResponseDTO alterar(@PathVariable Long id,@Valid @RequestBody EnderecoRequestDTO body,Authentication auth) {
        return service.editarEndereco(auth.getName(),id,body);
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void apagar(@PathVariable Long id,Authentication auth) { service.apagarEndereco(auth.getName(),id); }
}
