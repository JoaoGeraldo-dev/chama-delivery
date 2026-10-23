package com.chamadelivery.backend.dto;
import jakarta.validation.constraints.NotBlank;
public record PixRequestDTO(@NotBlank String cpfPagador) {}
