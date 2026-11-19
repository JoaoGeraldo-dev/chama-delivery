package com.chamadelivery.backend.service;

import com.chamadelivery.backend.model.Usuario;
import com.chamadelivery.backend.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class RecuperacaoSenhaService {
    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwords;
    private final RecuperacaoEmailService emailService;
    private final SecureRandom random = new SecureRandom();

    @Value("${chama.recuperacao.base-url:}") private String baseUrl;

    @Value("${chama.recuperacao.permitir-http-local:false}") private boolean permitirHttpLocal;

    public RecuperacaoSenhaService(UsuarioRepository usuarios, PasswordEncoder passwords,
                                  RecuperacaoEmailService emailService) {
        this.usuarios = usuarios;
        this.passwords = passwords;
        this.emailService = emailService;
    }

    private void exigirConfigurado() {
        if (!emailService.configurado() || !baseUrlValida())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Recuperação por e-mail ainda não está configurada. Contate o responsável.");
    }

    private boolean baseUrlValida() {
        try {
            URI uri = URI.create(baseUrl);
            if (uri.getHost() == null || uri.getUserInfo() != null || uri.getQuery() != null
                    || uri.getFragment() != null || !(uri.getPath().isEmpty() || uri.getPath().equals("/"))) return false;
            if ("https".equalsIgnoreCase(uri.getScheme())) return true;
            // Exceção explícita para abrir o link no mesmo computador durante homologação.
            return permitirHttpLocal && "http".equalsIgnoreCase(uri.getScheme())
                    && ("localhost".equalsIgnoreCase(uri.getHost()) || "127.0.0.1".equals(uri.getHost()));
        } catch (IllegalArgumentException ex) { return false; }
    }

    @Transactional
    public void solicitar(String email) {
        exigirConfigurado();
        // Resposta genérica no controlador: não revelar se um e-mail tem conta.
        if (email == null || email.isBlank() || email.length() > 254) return;
        Usuario usuario = usuarios.findByEmailForUpdate(email.trim().toLowerCase(Locale.ROOT)).orElse(null);
        if (usuario == null) return;
        Instant agora = Instant.now();
        if (usuario.getRecuperacaoSolicitadaEm() != null
                && usuario.getRecuperacaoSolicitadaEm().isAfter(agora.minus(Duration.ofMinutes(5)))) return;
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        usuario.setRecuperacaoTokenHash(hash(token));
        usuario.setRecuperacaoExpiraEm(agora.plus(Duration.ofMinutes(20)));
        usuario.setRecuperacaoSolicitadaEm(agora);
        usuarios.saveAndFlush(usuario);
        // Se o envio falhar, o @Transactional reverte o hash e permite nova tentativa.
        String link = baseUrl.replaceAll("/+$", "") + "/recuperar-senha.html#token=" + token;
        emailService.enviar(usuario.getEmail(), link);
    }

    @Transactional
    public void redefinir(String token, String novaSenha) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}") || novaSenha == null
                || novaSenha.length() < 12 || novaSenha.getBytes(StandardCharsets.UTF_8).length > 72
                || !novaSenha.matches("(?s).*\\p{L}.*") || !novaSenha.matches("(?s).*\\d.*")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Link inválido ou senha fora dos requisitos (12 caracteres, letras e números, até 72 bytes UTF-8)");
        }
        Usuario usuario = usuarios.findByRecuperacaoTokenHashForUpdate(hash(token)).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.BAD_REQUEST, "Link inválido ou expirado"));
        if (usuario.getRecuperacaoExpiraEm() == null
                || !usuario.getRecuperacaoExpiraEm().isAfter(Instant.now()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Link inválido ou expirado");
        if (passwords.matches(novaSenha, usuario.getSenha()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use uma senha diferente da anterior");
        usuario.setSenha(passwords.encode(novaSenha));
        usuario.setSessaoVersao(java.util.UUID.randomUUID().toString());
        usuario.setRecuperacaoTokenHash(null);
        usuario.setRecuperacaoExpiraEm(null);
        usuario.setRecuperacaoSolicitadaEm(null);
        usuarios.save(usuario);
    }

    private String hash(String valor) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(valor.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (Exception e) { throw new IllegalStateException("SHA-256 indisponível", e); }
    }

}
