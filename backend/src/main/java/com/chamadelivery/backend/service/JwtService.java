package com.chamadelivery.backend.service;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.chamadelivery.backend.model.Usuario;

@Service
public class JwtService {

    private final JwtEncoder jwtEncoder;

    public JwtService (JwtEncoder jwtEncoder){
        this.jwtEncoder = jwtEncoder;
    }

    public String gerarToken(Usuario usuario){
        Instant agora = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(usuario.getEmail())
                .claim("id", usuario.getId())
                .claim("nome", usuario.getNome())
                .claim("role", usuario.getRole().name())
                .claim("versaoSessao", usuario.getSessaoVersao())
                .claim("seguranca094", true)
                .issuedAt(agora)
                .expiresAt(agora.plus(2, ChronoUnit.HOURS))
                .build();

        return jwtEncoder
                .encode(JwtEncoderParameters.from(claims))
                .getTokenValue();


    }


}
