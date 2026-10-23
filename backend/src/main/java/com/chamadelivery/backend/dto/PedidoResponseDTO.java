package com.chamadelivery.backend.dto;

import com.chamadelivery.backend.model.PedidoStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter @AllArgsConstructor
public class PedidoResponseDTO {
    private Long id;
    private PedidoStatus status;
    private LocalDateTime dataCriacao;
    private BigDecimal total;
    private List<ItemPedidoResponseDTO> itens;
    private BigDecimal subtotal;
    private BigDecimal frete;
    private String enderecoEntrega;
    private Long entregadorId;
    private String entregadorNome;
    private LocalDateTime dataEntregaConfirmada;
    private boolean contemAlcool;
    private com.chamadelivery.backend.model.FormaPagamento formaPagamento;
    private com.chamadelivery.backend.model.StatusPagamento statusPagamento;
    private BigDecimal trocoPara;

}
