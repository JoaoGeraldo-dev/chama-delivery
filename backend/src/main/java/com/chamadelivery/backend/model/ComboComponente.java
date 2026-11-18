package com.chamadelivery.backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Receita de um combo: unidades físicas consumidas de cada bebida. */
@Entity
@Table(name = "combo_componentes", uniqueConstraints =
        @UniqueConstraint(name = "uk_combo_produto", columnNames = {"combo_id", "produto_id"}))
@Getter @Setter
public class ComboComponente {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "combo_id", nullable = false)
    private Produto combo;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "produto_id", nullable = false)
    private Produto produto;

    @Column(nullable = false)
    private Integer quantidade;
}
