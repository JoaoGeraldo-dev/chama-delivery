package com.chamadelivery.backend;

import com.chamadelivery.backend.controller.UsuarioController;
import com.chamadelivery.backend.dto.SolicitarRecuperacaoDTO;
import com.chamadelivery.backend.model.Role;
import com.chamadelivery.backend.model.Usuario;
import com.chamadelivery.backend.repository.UsuarioRepository;
import com.chamadelivery.backend.service.RecuperacaoEmailService;
import com.chamadelivery.backend.service.RecuperacaoSenhaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RecuperacaoSenhaServiceTest {
    private static final String EMAIL = "conta@example.test";
    private static final String SENHA_ANTIGA = "SenhaAntiga123";
    private static final String SENHA_NOVA = "SenhaNova4567";
    private static final String TOKEN = "A".repeat(43);
    private UsuarioRepository usuarios;
    private RecuperacaoEmailService emails;
    private PasswordEncoder passwords;
    private RecuperacaoSenhaService service;

    @BeforeEach
    void preparar() {
        usuarios = mock(UsuarioRepository.class);
        emails = mock(RecuperacaoEmailService.class);
        passwords = new BCryptPasswordEncoder(4);
        service = new RecuperacaoSenhaService(usuarios, passwords, emails);
        ReflectionTestUtils.setField(service, "baseUrl", "https://chama.example.test");
        when(emails.configurado()).thenReturn(true);
    }

    private Usuario usuario(Role role) {
        Usuario u = new Usuario();
        u.setEmail(EMAIL);
        u.setRole(role);
        u.setSenha(passwords.encode(SENHA_ANTIGA));
        u.setSessaoVersao(UUID.randomUUID().toString());
        return u;
    }

    private static String hash(String token) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8)));
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void todasAsContasPodemSolicitarERedefinirSemMudarPermissoes(Role role) throws Exception {
        Usuario u = usuario(role);
        String sessaoAntes = u.getSessaoVersao();
        when(usuarios.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(u));
        Instant antes = Instant.now();
        service.solicitar("  CONTA@example.test  ");
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(emails).enviar(eq(EMAIL), link.capture());
        assertTrue(link.getValue().startsWith("https://chama.example.test/recuperar-senha.html#token="));
        String token = link.getValue().split("#token=", 2)[1];
        assertTrue(token.matches("[A-Za-z0-9_-]{43}"));
        assertEquals(hash(token), u.getRecuperacaoTokenHash());
        assertNotEquals(token, u.getRecuperacaoTokenHash());
        assertFalse(u.getRecuperacaoExpiraEm().isBefore(antes.plusSeconds(1200)));
        assertFalse(u.getRecuperacaoExpiraEm().isAfter(Instant.now().plusSeconds(1200)));
        verify(usuarios).saveAndFlush(u);
        assertTrue(passwords.matches(SENHA_ANTIGA, u.getSenha()));
        assertEquals(sessaoAntes, u.getSessaoVersao());

        when(usuarios.findByRecuperacaoTokenHashForUpdate(hash(token))).thenAnswer(inv ->
                hash(token).equals(u.getRecuperacaoTokenHash()) ? Optional.of(u) : Optional.empty());
        service.redefinir(token, SENHA_NOVA);
        assertTrue(passwords.matches(SENHA_NOVA, u.getSenha()));
        assertFalse(passwords.matches(SENHA_ANTIGA, u.getSenha()));
        assertNotEquals(sessaoAntes, u.getSessaoVersao());
        assertEquals(role, u.getRole());
        assertNull(u.getRecuperacaoTokenHash());
        assertNull(u.getRecuperacaoExpiraEm());
        assertNull(u.getRecuperacaoSolicitadaEm());
        verify(usuarios).save(u);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.redefinir(token, "OutraSenha1234")).getStatusCode());
    }

    @Test
    void emailInexistenteNaoGeraTokenNemEnviaEmail() {
        when(usuarios.findByEmailForUpdate(EMAIL)).thenReturn(Optional.empty());
        service.solicitar(EMAIL);
        verify(emails, never()).enviar(anyString(), anyString());
        verify(usuarios, never()).saveAndFlush(any());
    }

    @Test
    void intervaloDeCincoMinutosEvitaNovoEnvio() {
        Usuario u = usuario(Role.CLIENTE);
        u.setRecuperacaoSolicitadaEm(Instant.now().minusSeconds(60));
        when(usuarios.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(u));
        service.solicitar(EMAIL);
        verify(emails, never()).enviar(anyString(), anyString());
        verify(usuarios, never()).saveAndFlush(any());
    }

    @Test
    void tokenExpiradoNaoAlteraSenhaNemSessao() throws Exception {
        Usuario u = usuario(Role.ENTREGADOR);
        String sessao = u.getSessaoVersao();
        u.setRecuperacaoExpiraEm(Instant.now().minusSeconds(1));
        when(usuarios.findByRecuperacaoTokenHashForUpdate(hash(TOKEN))).thenReturn(Optional.of(u));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.redefinir(TOKEN, SENHA_NOVA)).getStatusCode());
        assertTrue(passwords.matches(SENHA_ANTIGA, u.getSenha()));
        assertEquals(sessao, u.getSessaoVersao());
        verify(usuarios, never()).save(any());
    }

    @Test
    void senhaInvalidaOuMaiorQueLimiteBcryptNaoConsultaToken() {
        for (String senha : new String[]{"curta1", "apenasletras", "123456789012", "é".repeat(36) + "1"}) {
            assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                    () -> service.redefinir(TOKEN, senha)).getStatusCode());
        }
        verifyNoInteractions(usuarios);
    }

    @Test
    void senhaAnteriorNaoPodeSerReutilizada() throws Exception {
        Usuario u = usuario(Role.ADMIN);
        u.setRecuperacaoExpiraEm(Instant.now().plusSeconds(120));
        when(usuarios.findByRecuperacaoTokenHashForUpdate(hash(TOKEN))).thenReturn(Optional.of(u));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.redefinir(TOKEN, SENHA_ANTIGA)).getStatusCode());
        verify(usuarios, never()).save(any());
    }

    @Test
    void httpLocalPrecisaDePermissaoExplicita() {
        ReflectionTestUtils.setField(service, "baseUrl", "http://localhost:8081");
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, assertThrows(ResponseStatusException.class,
                () -> service.solicitar(EMAIL)).getStatusCode());
        verifyNoInteractions(usuarios);
        ReflectionTestUtils.setField(service, "permitirHttpLocal", true);
        Usuario u = usuario(Role.CLIENTE);
        when(usuarios.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(u));
        service.solicitar(EMAIL);
        verify(emails).enviar(eq(EMAIL), startsWith("http://localhost:8081/recuperar-senha.html#token="));
    }

    @Test
    void httpExternoEUrlComCredencialNaoSaoAceitos() {
        ReflectionTestUtils.setField(service, "permitirHttpLocal", true);
        for (String url : new String[]{"http://localhost.example.test", "http://192.168.0.1:8081",
                "https://usuario@chama.example.test", "https://chama.example.test?token=x"}) {
            ReflectionTestUtils.setField(service, "baseUrl", url);
            assertEquals(HttpStatus.SERVICE_UNAVAILABLE, assertThrows(ResponseStatusException.class,
                    () -> service.solicitar(EMAIL)).getStatusCode());
        }
        verifyNoInteractions(usuarios);
    }

    @Test
    void falhaNoEnvioPropagaParaRollbackEControladorMantemRespostaGenerica() {
        Usuario u = usuario(Role.CLIENTE);
        when(usuarios.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(u));
        doThrow(new RecuperacaoEmailService.FalhaEnvio()).when(emails).enviar(anyString(), anyString());
        assertThrows(RecuperacaoEmailService.FalhaEnvio.class, () -> service.solicitar(EMAIL));
        // Mockito não abre transações reais: o rollback no MySQL requer teste de integração.
        RecuperacaoSenhaService mockService = mock(RecuperacaoSenhaService.class);
        UsuarioController controller = new UsuarioController(null, null, mockService);
        doThrow(new RecuperacaoEmailService.FalhaEnvio()).when(mockService).solicitar(EMAIL);
        assertEquals(HttpStatus.ACCEPTED, controller.solicitarRecuperacao(new SolicitarRecuperacaoDTO(EMAIL)).getStatusCode());
        assertEquals(HttpStatus.ACCEPTED, controller.solicitarRecuperacao(new SolicitarRecuperacaoDTO("ausente@example.test")).getStatusCode());
    }
}
