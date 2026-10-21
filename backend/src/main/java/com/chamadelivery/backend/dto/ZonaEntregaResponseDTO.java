package com.chamadelivery.backend.dto;

import java.math.BigDecimal;
public record ZonaEntregaResponseDTO(Long id, String bairro, String cidade, String uf, BigDecimal taxa, boolean ativo) {}
