package com.chamadelivery.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class ItemPedidoRequestDTO {

    private Long produtoId;
    private Integer quantidade;

    @Getter
    @AllArgsConstructor
    public static class ItemPedidoResponseDTO {

        private Long id;
        private Long produtoId;
        private String produtoNome;
        private Integer quantidade;
        private BigDecimal precoUnitario;
    }
}