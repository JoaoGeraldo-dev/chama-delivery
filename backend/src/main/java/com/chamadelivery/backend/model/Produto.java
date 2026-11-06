package com.chamadelivery.backend.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@Table(name = "produtos")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor

public class Produto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    private String descricao;

    @Column(nullable = false, precision = 20, scale = 2)
    private BigDecimal preco;

    @Column(nullable = false)
    private Integer estoque;

    /** Custo medio estimado, visivel somente no endpoint financeiro ADMIN. */
    @JsonIgnore
    @Column(name = "custo_unitario", precision = 14, scale = 2)
    private BigDecimal custoUnitario;

    @Column(length = 500)
    private String imagemUrl;

    /** Nulo apenas em produtos anteriores à classificação; os demais devem ser marcados pelo ADMIN. */
    @Column(name = "alcoolico")
    private Boolean alcoolico;

    @Transient
    public boolean isRestritoMaioridade() {
        return ClassificacaoEtaria.restrito(alcoolico, categoria == null ? null : categoria.getNome());
    }

    @Column(nullable = false)
    private Boolean ativo = true;

    @ManyToOne
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;



}
