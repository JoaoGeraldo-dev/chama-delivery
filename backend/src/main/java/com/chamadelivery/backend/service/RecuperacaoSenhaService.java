package com.chamadelivery.backend.service;

import com.chamadelivery.backend.model.Role;
import com.chamadelivery.backend.model.Usuario;
import com.chamadelivery.backend.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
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
    private final SecureRandom random = new SecureRandom();

    @Value("${chama.recuperacao.resend-api-key:}") private String resendKey;
    @Value("${chama.recuperacao.email-remetente:}") private String remetente;
    @Value("${chama.recuperacao.base-url:}") private String baseUrl;

    public RecuperacaoSenhaService(UsuarioRepository usuarios, PasswordEncoder passwords) {
        this.usuarios = usuarios;
        this.passwords = passwords;
    }

    private void exigirConfigurado() {
        if (resendKey.isBlank() || remetente.isBlank() || !baseUrl.startsWith("https://"))
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Recuperação por e-mail ainda não está configurada. Contate o responsável.");
    }

    @Transactional
    public void solicitar(String email) {
        exigirConfigurado();
        // Resposta genérica no controlador: não revelar se um e-mail tem conta ADMIN.
        if (email == null || email.isBlank() || email.length() > 254) return;
        Usuario usuario = usuarios.findByEmailForUpdate(email.trim().toLowerCase(Locale.ROOT)).orElse(null);
        if (usuario == null || usuario.getRole() != Role.ADMIN) return;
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
        String link = baseUrl.replaceAll("/+$", "") + "/recuperar-senha.html?token=" + token;
        enviarEmail(usuario.getEmail(), link);
    }

    @Transactional
    public void redefinir(String token, String novaSenha) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}") || novaSenha == null
                || novaSenha.length() < 12 || novaSenha.length() > 128
                || !novaSenha.matches("(?s).*\\p{L}.*") || !novaSenha.matches("(?s).*\\d.*")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Link inválido ou senha fora dos requisitos (12 caracteres, letras e números)");
        }
        Usuario usuario = usuarios.findByRecuperacaoTokenHashForUpdate(hash(token)).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.BAD_REQUEST, "Link inválido ou expirado"));
        if (usuario.getRole() != Role.ADMIN || usuario.getRecuperacaoExpiraEm() == null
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

    private void enviarEmail(String destino, String link) {
        String corpo = "Use este link uma única vez, em até 20 minutos, para redefinir a senha de ADMIN do Chama Delivery: " + link
                + "\n\nSe não solicitou, ignore.\n";
        String payload = "{\"from\":\"" + escapar(remetente) + "\",\"to\":[\"" + escapar(destino)
                + "\"],\"subject\":\"Recuperar acesso ADMIN - Chama Delivery\",\"text\":\"" + escapar(corpo) + "\"}";
        try (HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.resend.com/emails"))
                    .timeout(Duration.ofSeconds(8))
                    .header("Authorization", "Bearer " + resendKey)
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "ChamaDelivery/0.9.4")
                    .POST(HttpRequest.BodyPublishers.ofString(payload)).build();
            HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() < 200 || response.statusCode() >= 300)
                throw new IllegalStateException("Provedor de email retornou HTTP " + response.statusCode());
        } catch (Exception e) {
            // Não gravar API key, link nem token em logs.
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Não foi possível enviar o e-mail agora. Tente novamente mais tarde.");
        }
    }

    private static String escapar(String texto) {
        return texto.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r");
    }
}
