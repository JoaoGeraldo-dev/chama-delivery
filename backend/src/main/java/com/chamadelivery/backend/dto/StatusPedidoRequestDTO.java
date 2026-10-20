package com.chamadelivery.backend.dto;
import com.chamadelivery.backend.model.PedidoStatus;
import lombok.Getter;
import lombok.Setter;
@Getter @Setter
public class StatusPedidoRequestDTO {
    private PedidoStatus status;
}
