package com.chamadelivery.backend.controller;
import com.chamadelivery.backend.dto.*;
import com.chamadelivery.backend.service.UsuarioService;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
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
    // Clientes antigos informam a data de nascimento somente quando forem comprar.
    @GetMapping("/maioridade")
    public Map<String, Boolean> consultarMaioridade(Authentication auth) {
        return usuarioService.consultarMaioridade(auth.getName());
    }
    @PostMapping("/maioridade")
    public Map<String, Boolean> confirmarMaioridade(@RequestBody MaioridadeRequestDTO dto, Authentication auth) {
        return usuarioService.confirmarMaioridade(auth.getName(),
                dto == null ? null : dto.getDataNascimento());
    }
    @PostMapping("/login")
    public LoginResponseDTO login(@RequestBody LoginRequestDTO dto) { return usuarioService.login(dto); }
}
