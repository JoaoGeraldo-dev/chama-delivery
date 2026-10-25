package com.chamadelivery.backend.dto;

import com.chamadelivery.backend.model.Role;

public record PerfilResponseDTO(Long id, String nome, String email, Role role, boolean fotoDisponivel) {}
