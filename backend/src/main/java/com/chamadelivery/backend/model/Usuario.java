package com.chamadelivery.backend.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.Instant;

@Entity
@Table(name = "usuarios")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String senha;

    // Compatibilidade: usuários anteriores à V06.1 ainda não possuem data de nascimento.
    @Column(name = "data_nascimento")
    private LocalDate dataNascimento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    // Mantido como VARCHAR(36) para preservar a coluna já criada pela antiga V09.4
    // na Aiven; jamais converter esta coluna para BIGINT durante o deploy.
    @Column(name = "sessao_versao", length = 36)
    private String sessaoVersao;

    // Apenas o hash SHA-256 de um token temporário é armazenado; nunca o token original.
    @Column(name = "recuperacao_token_hash", length = 64)
    private String recuperacaoTokenHash;

    @Column(name = "recuperacao_expira_em")
    private Instant recuperacaoExpiraEm;

    @Column(name = "recuperacao_solicitada_em")
    private Instant recuperacaoSolicitadaEm;

}
