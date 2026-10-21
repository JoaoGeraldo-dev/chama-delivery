package com.chamadelivery.backend.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import java.util.List;

@Getter @Setter
public class CheckoutRequestDTO {
    @NotNull private Long enderecoId;
    @NotNull private List<ItemPedidoRequestDTO> itens;
}
