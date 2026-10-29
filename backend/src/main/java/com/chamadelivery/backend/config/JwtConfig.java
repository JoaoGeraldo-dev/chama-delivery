package com.chamadelivery.backend.config;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.nio.charset.StandardCharsets;
import com.chamadelivery.backend.repository.UsuarioRepository;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.JwtValidators;

@Configuration
public class JwtConfig {

    @Value("${jwt.secret}")
    private String secret;

    @Bean
    public SecretKey secretKey() {
        return new SecretKeySpec(
                secret.getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"
        );
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey secretKey) {
        return NimbusJwtEncoder
                .withSecretKey(secretKey)
                .build();
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey secretKey, UsuarioRepository usuarios) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKey).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(jwt -> {
            String email = jwt.getSubject();
            String versao = jwt.getClaimAsString("versaoSessao");
            String role = jwt.getClaimAsString("role");
            if (email != null && versao != null && role != null) {
                var usuario = usuarios.findByEmail(email);
                if (usuario.isPresent() && versao.equals(usuario.get().getSessaoVersao())
                        && role.equals(usuario.get().getRole().name())) {
                    return OAuth2TokenValidatorResult.success();
                }
            }
            // Versao antiga, token de conta excluida ou troca de senha: HTTP 401.
            return OAuth2TokenValidatorResult.failure(new OAuth2Error(
                    "invalid_token", "Sessao revogada. Entre novamente.", null));
        }));
        return decoder;
    }
}