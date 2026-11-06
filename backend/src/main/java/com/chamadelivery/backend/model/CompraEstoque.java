package com.chamadelivery.backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Lancamento imutavel de compra: nao depende da existencia futura do produto. */
@Entity
@Table(name = "compras_estoque", indexes=@Index(name="idx_compras_estoque_data", columnList="data_compra"))
@Getter @Setter
public class CompraEstoque {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @Column(name="produto_id", nullable=false)
    private Long produtoId;
    @Column(name="produto_nome", nullable=false, length=120)
    private String produtoNome;
    @Column(nullable=false)
    private Integer quantidade;
    @Column(name="custo_unitario", nullable=false, precision=14, scale=2)
    private BigDecimal custoUnitario;
    @Column(nullable=false, precision=18, scale=2)
    private BigDecimal total;
    @Column(name="data_compra", nullable=false)
    private LocalDateTime dataCompra;
}
