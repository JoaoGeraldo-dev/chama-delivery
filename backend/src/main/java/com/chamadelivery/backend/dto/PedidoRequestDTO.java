package com.chamadelivery.backend.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class PedidoRequestDTO {

    private List<ItemPedidoRequestDTO> itens;
}
