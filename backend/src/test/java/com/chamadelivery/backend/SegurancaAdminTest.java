package com.chamadelivery.backend;

import com.chamadelivery.backend.config.JwtConfig;
import com.chamadelivery.backend.model.Role;
import com.chamadelivery.backend.model.Usuario;
import com.chamadelivery.backend.repository.UsuarioRepository;
import com.chamadelivery.backend.service.JwtService;
import com.chamadelivery.backend.service.UsuarioService;
import com.chamadelivery.backend.service.TentativasLoginService;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SegurancaAdminTest {

    private Usuario admin(BCryptPasswordEncoder passwords) {
        Usuario admin = new Usuario();
        admin.setId(12L);
        admin.setNome("Admin de Teste");
        admin.setEmail("admin.teste@example.com");
        admin.setSenha(passwords.encode("SenhaAntiga123"));
        admin.setRole(Role.ADMIN);
        admin.setSessaoVersao("sessao-antiga-aabbcc");
        return admin;
    }

    @Test
    void alterarSenhaRevogaSessaoECodificaNovaSenha() {
        UsuarioRepository repo = mock(UsuarioRepository.class);
        BCryptPasswordEncoder passwords = new BCryptPasswordEncoder(4);
        Usuario admin = admin(passwords);
        when(repo.findByEmailForUpdate(admin.getEmail())).thenReturn(Optional.of(admin));
        UsuarioService service = new UsuarioService(repo, passwords, mock(JwtService.class), new TentativasLoginService());

        service.alterarSenha(admin.getEmail(), "SenhaAntiga123", "NovaSenhaMaisSegura456");

        assertTrue(passwords.matches("NovaSenhaMaisSegura456", admin.getSenha()));
        assertNotEquals("sessao-antiga-aabbcc", admin.getSessaoVersao());
        verify(repo).save(admin);
    }

    @Test
    void senhaAtualErradaNaoMudaToken() {
        UsuarioRepository repo = mock(UsuarioRepository.class);
        BCryptPasswordEncoder passwords = new BCryptPasswordEncoder(4);
        Usuario admin = admin(passwords);
        when(repo.findByEmailForUpdate(admin.getEmail())).thenReturn(Optional.of(admin));
        UsuarioService service = new UsuarioService(repo, passwords, mock(JwtService.class), new TentativasLoginService());

        assertThrows(ResponseStatusException.class,
                () -> service.alterarSenha(admin.getEmail(), "senhaErrada", "NovaSenhaMaisSegura456"));
        assertEquals("sessao-antiga-aabbcc", admin.getSessaoVersao());
        verify(repo, never()).save(any());
    }

    @Test
    void jwtAntigoOuRoleAlteradaERejeitado() {
        UsuarioRepository repo = mock(UsuarioRepository.class);
        BCryptPasswordEncoder passwords = new BCryptPasswordEncoder(4);
        Usuario admin = admin(passwords);
        when(repo.findById(12L)).thenReturn(Optional.of(admin));
        JwtConfig config = new JwtConfig();
        ReflectionTestUtils.setField(config, "secret", "teste-jwt-nao-usar-em-producao-1234567890");
        JwtEncoder encoder = config.jwtEncoder(config.secretKey());
        JwtDecoder decoder = config.jwtDecoder(config.secretKey(), repo);
        String token = new JwtService(encoder).gerarToken(admin);

        assertEquals(admin.getEmail(), decoder.decode(token).getSubject());
        admin.setSessaoVersao("sessao-nova-ddeeff");
        assertThrows(BadJwtException.class, () -> decoder.decode(token));
        admin.setSessaoVersao("sessao-antiga-aabbcc");
        admin.setRole(Role.CLIENTE);
        assertThrows(BadJwtException.class, () -> decoder.decode(token));
    }
}
