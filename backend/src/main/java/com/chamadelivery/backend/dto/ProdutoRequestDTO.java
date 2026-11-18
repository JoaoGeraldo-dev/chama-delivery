package com.chamadelivery.backend.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class ProdutoRequestDTO {

    private String nome;
    private String descricao;
    private BigDecimal preco;
    private Integer estoque;
    private String imagemUrl;
    private Boolean ativo;
    private Boolean alcoolico;
    private Long categoriaId;
    /** Obrigatório para categoria Combos; cada item referencia uma bebida existente. */
    private java.util.List<ComboItemRequestDTO> comboItens;
}
