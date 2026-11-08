package com.chamadelivery.backend.dto;

/** Quantidade de uma bebida física em uma unidade do combo. */
public record ComboItemRequestDTO(Long produtoId, Integer quantidade) { }
