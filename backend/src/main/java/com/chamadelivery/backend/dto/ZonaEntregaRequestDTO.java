package com.chamadelivery.backend.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;

@Getter @Setter
public class ZonaEntregaRequestDTO {
    @NotBlank @Size(max=90) private String bairro;
    @NotBlank @Size(max=90) private String cidade;
    @NotBlank @Pattern(regexp="[a-zA-Z]{2}") private String uf;
    @NotNull @DecimalMin("0.00") @Digits(integer=8, fraction=2) private BigDecimal taxa;
    private boolean ativo = true;
}
