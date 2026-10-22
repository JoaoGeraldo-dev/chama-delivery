package com.chamadelivery.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class EntregadorCadastroDTO {
    @NotBlank private String nome;
    @Email @NotBlank private String email;
    @NotBlank @Size(min = 8, message = "Senha deve ter pelo menos 8 caracteres")
    private String senha;
}
