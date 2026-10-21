package com.chamadelivery.backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;

@Entity
@Table(name = "zonas_entrega")
@Getter @Setter @NoArgsConstructor
public class ZonaEntrega {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 90)
    private String bairro;
    @Column(nullable = false, length = 90)
    private String cidade;
    @Column(nullable = false, length = 2)
    private String uf;
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal taxa;
    @Column(nullable = false)
    private boolean ativo = true;
}
