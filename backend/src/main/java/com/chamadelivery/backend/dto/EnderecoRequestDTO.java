package com.chamadelivery.backend.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class EnderecoRequestDTO {
    @NotBlank @Size(max = 160) private String logradouro;
    @NotBlank @Size(max = 20) private String numero;
    @Size(max = 100) private String complemento;
    @NotBlank @Size(max = 90) private String bairro;
    @NotBlank @Size(max = 90) private String cidade;
    @NotBlank @Pattern(regexp = "[a-zA-Z]{2}", message = "UF deve ter 2 letras") private String uf;
    @NotBlank @Pattern(regexp = "\\d{5}-?\\d{3}", message = "CEP deve ter 8 dígitos") private String cep;
    @Size(max = 160) private String referencia;
}
