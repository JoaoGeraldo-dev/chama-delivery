package com.chamadelivery.backend.controller;
import com.chamadelivery.backend.dto.*;
import com.chamadelivery.backend.service.UsuarioService;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/usuarios")
public class UsuarioController {
    private final UsuarioService usuarioService;
    public UsuarioController(UsuarioService usuarioService) { this.usuarioService = usuarioService; }
    @PostMapping
    public UsuarioResponseDTO cadastrar(@RequestBody UsuarioRequestDTO dto) { return usuarioService.cadastrar(dto); }
    @GetMapping("/{id}")
    public UsuarioResponseDTO buscarPorId(@PathVariable Long id, Authentication auth) {
        UsuarioResponseDTO user = usuarioService.buscarResponsePorId(id);
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        if (!admin && !user.getEmail().equals(auth.getName())) throw new AccessDeniedException("Acesso negado");
        return user;
    }
    @PostMapping("/login")
    public LoginResponseDTO login(@RequestBody LoginRequestDTO dto) { return usuarioService.login(dto); }
}
