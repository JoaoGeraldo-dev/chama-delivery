package com.chamadelivery.backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "notificacoes_cliente", uniqueConstraints =
    @UniqueConstraint(name = "uk_notif_pedido_tipo", columnNames = {"pedido_id", "tipo"}),
    indexes = @Index(name = "idx_notif_usuario_data", columnList = "usuario_id, criada_em"))
@Getter @Setter
public class NotificacaoCliente {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Pedido pedido;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 48)
    private TipoNotificacao tipo;

    @Column(nullable = false, length = 130)
    private String titulo;

    @Column(nullable = false, length = 600)
    private String mensagem;

    @Column(name = "criada_em", nullable = false)
    private LocalDateTime criadaEm;

    @Column(name = "lida_em")
    private LocalDateTime lidaEm;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_email", nullable = false, length = 20)
    private StatusEmailNotificacao statusEmail;

    @Column(name = "tentativas_email", nullable = false)
    private int tentativasEmail;
}
