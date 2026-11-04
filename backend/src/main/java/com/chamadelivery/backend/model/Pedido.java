package com.chamadelivery.backend.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "pedidos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Pedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @ManyToOne
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PedidoStatus status;

    @Column(nullable = false)
    private LocalDateTime dataCriacao;

    @Column(nullable = false)
    private BigDecimal total;

    // Campos novos são opcionais para preservar pedidos de versões anteriores.
    @Column(precision = 10, scale = 2)
    private BigDecimal subtotal;

    @Column(precision = 10, scale = 2)
    private BigDecimal frete;

    @Column(name = "endereco_entrega", length = 700)
    private String enderecoEntrega;

    // Nullable para preservar pedidos anteriores à V07.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "entregador_id")
    private Usuario entregador;

    @Column(name = "data_atribuicao_entrega")
    private LocalDateTime dataAtribuicaoEntrega;

    @Column(name = "data_entrega_confirmada")
    private LocalDateTime dataEntregaConfirmada;

    @Column(name = "maioridade_verificada_entrega")
    private Boolean maioridadeVerificadaEntrega;

    // Nulos apenas para pedidos históricos. Novos pedidos têm status de pagamento explícito.
    @Enumerated(EnumType.STRING)
    @Column(name="forma_pagamento", length=24)
    private FormaPagamento formaPagamento;

    @Enumerated(EnumType.STRING)
    @Column(name="status_pagamento", length=28)
    private StatusPagamento statusPagamento;

    @Column(name="troco_para", precision=10, scale=2)
    private BigDecimal trocoPara;

    @Column(name="pagamento_em")
    private LocalDateTime pagamentoEm;

    @Column(name="checkout_token", length=36, unique=true)
    private String checkoutToken;

    @Column(name="asaas_pagamento_id", length=100, unique=true)
    private String asaasPagamentoId;

    // Identificadores públicos do provedor; tokens/chaves ficam SOMENTE nas variáveis de ambiente.
    @Column(name="mp_preferencia_id", length=140, unique=true)
    private String mpPreferenciaId;

    @Column(name="mp_checkout_url", length=800)
    private String mpCheckoutUrl;

    @Column(name="mp_pagamento_id", length=100, unique=true)
    private String mpPagamentoId;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ItemPedido> itens;


}
