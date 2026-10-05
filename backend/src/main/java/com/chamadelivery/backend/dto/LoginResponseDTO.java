package com.chamadelivery.backend.dto;

import com.chamadelivery.backend.model.Role;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class LoginResponseDTO {

    private String token;
    private Long id;
    private String nome;
    private String email;
    private Role role;
}
