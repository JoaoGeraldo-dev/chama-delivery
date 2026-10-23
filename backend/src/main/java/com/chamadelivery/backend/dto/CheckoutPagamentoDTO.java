package com.chamadelivery.backend.dto;
import com.chamadelivery.backend.model.FormaPagamento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;
import java.util.List;
public record CheckoutPagamentoDTO(
    @NotNull Long enderecoId,
    @NotEmpty List<@Valid ItemPedidoRequestDTO> itens,
    @NotNull FormaPagamento formaPagamento,
    BigDecimal trocoPara,
    @NotBlank String checkoutToken
) {}
