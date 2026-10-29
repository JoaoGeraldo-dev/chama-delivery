package com.chamadelivery.backend.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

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

    // V09.4: ao trocar a senha esta versao muda e invalida todos os JWTs anteriores.
    // Nullable para migrar automaticamente os usuarios existentes sem perder dados.
    @Column(name = "sessao_versao", length = 36)
    private String sessaoVersao;

}
