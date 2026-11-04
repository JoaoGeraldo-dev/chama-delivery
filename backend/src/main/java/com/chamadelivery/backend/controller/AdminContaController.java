package com.chamadelivery.backend.controller;

import com.chamadelivery.backend.dto.UsuarioResponseDTO;
import com.chamadelivery.backend.service.UsuarioService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/admin/contas")
public class AdminContaController {
    private final UsuarioService usuarios;
    public AdminContaController(UsuarioService usuarios) { this.usuarios = usuarios; }

    @GetMapping
    public List<UsuarioResponseDTO> listarAdministradores() { return usuarios.listarAdministradores(); }

    @PatchMapping("/{id}/revogar")
    public ResponseEntity<Void> revogar(@PathVariable Long id, Authentication auth) {
        usuarios.revogarAdministrador(auth.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
