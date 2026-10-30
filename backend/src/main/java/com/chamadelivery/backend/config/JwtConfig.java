package com.chamadelivery.backend.config;

import com.chamadelivery.backend.model.Usuario;
import com.chamadelivery.backend.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.*;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

@Configuration
public class JwtConfig {

    @Value("${jwt.secret}")
    private String secret;

    @Bean
    public SecretKey secretKey() {
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey secretKey) {
        return NimbusJwtEncoder.withSecretKey(secretKey).build();
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey secretKey, UsuarioRepository usuarios) {
        NimbusJwtDecoder original = NimbusJwtDecoder.withSecretKey(secretKey).build();
        return token -> {
            // Primeiro valida assinatura, expiração e formato pelo decoder oficial.
            Jwt jwt = original.decode(token);
            Object idClaim = jwt.getClaim("id");
            String versaoToken = jwt.getClaimAsString("versaoSessao");
            if (!(idClaim instanceof Number) || versaoToken == null || versaoToken.isBlank()
                    || !Boolean.TRUE.equals(jwt.getClaim("seguranca094")))
                throw new BadJwtException("Sessão desatualizada; entre novamente");

            Optional<Usuario> encontrado = usuarios.findById(((Number) idClaim).longValue());
            if (encontrado.isEmpty()) throw new BadJwtException("Sessão não autorizada");
            Usuario usuario = encontrado.get();
            String versaoAtual = usuario.getSessaoVersao();
            if (!versaoToken.equals(versaoAtual)
                    || !usuario.getEmail().equals(jwt.getSubject())
                    || !usuario.getRole().name().equals(jwt.getClaimAsString("role"))) {
                throw new BadJwtException("Sessão revogada; entre novamente");
            }
            return jwt;
        };
    }
}
