package com.chamadelivery.backend.dto;

import com.chamadelivery.backend.model.Role;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class UsuarioResponseDTO {
    private long id;
    private String nome;
    private String email;
    private Role role;
}
