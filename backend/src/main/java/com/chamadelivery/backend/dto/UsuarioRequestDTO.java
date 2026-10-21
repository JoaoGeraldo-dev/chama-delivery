package com.chamadelivery.backend.dto;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;
@Getter @Setter
public class UsuarioRequestDTO {
    private String nome;
    private String email;
    private String senha;
    private LocalDate dataNascimento;
}
