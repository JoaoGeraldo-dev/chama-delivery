package com.chamadelivery.backend.service;

import com.chamadelivery.backend.model.*;
import com.chamadelivery.backend.repository.NotificacaoClienteRepository;
import com.chamadelivery.backend.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class NotificacoesService {
    private final NotificacaoClienteRepository notificacoes;
    private final UsuarioRepository usuarios;
    private final boolean emailAtivo;

    public NotificacoesService(NotificacaoClienteRepository notificacoes, UsuarioRepository usuarios,
                              @Value("${chama.notificacoes.email.enabled:false}") boolean emailAtivo) {
        this.notificacoes = notificacoes;
        this.usuarios = usuarios;
        this.emailAtivo = emailAtivo;
    }

    public record Aviso(Long id, Long pedidoId, TipoNotificacao tipo, String titulo, String mensagem,
                       LocalDateTime criadaEm, boolean lida) {}

    private static Aviso dto(NotificacaoCliente n) {
        return new Aviso(n.getId(), n.getPedido().getId(), n.getTipo(), n.getTitulo(),
                n.getMensagem(), n.getCriadaEm(), n.getLidaEm() != null);
    }

    private Long usuario(String email) {
        return usuarios.findByEmail(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sessão inválida")).getId();
    }

    @Transactional(readOnly = true)
    public List<Aviso> listar(String email) {
        return notificacoes.findTop50ByUsuarioIdOrderByCriadaEmDesc(usuario(email))
                .stream().map(NotificacoesService::dto).toList();
    }

    @Transactional(readOnly = true)
    public long contarNaoLidas(String email) {
        return notificacoes.countByUsuarioIdAndLidaEmIsNull(usuario(email));
    }

    @Transactional
    public void marcarLida(String email, Long id) {
        NotificacaoCliente n = notificacoes.findByIdAndUsuarioId(id, usuario(email)).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Notificação não encontrada"));
        if (n.getLidaEm() == null) n.setLidaEm(LocalDateTime.now());
    }

    @Transactional
    public void marcarTodasLidas(String email) {
        notificacoes.marcarTodasLidas(usuario(email));
    }

    // Chamado dentro da MESMA transação do status do pedido. Se ela falhar, o aviso
    // também sofre rollback. Eventos repetidos não geram duas notificações.
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(Pedido pedido, TipoNotificacao tipo) {
        if (pedido.getUsuario() == null || pedido.getId() <= 0 ||
                notificacoes.existsByPedidoIdAndTipo(pedido.getId(), tipo)) return;

        String titulo;
        String mensagem;
        switch (tipo) {
            case PAGAMENTO_APROVADO -> {
                titulo = "Pagamento confirmado";
                mensagem = "Recebemos o pagamento do pedido #" + pedido.getId() +
                        ". Agora a loja vai analisar e confirmar seu pedido.";
            }
            case PEDIDO_CONFIRMADO -> {
                titulo = "Pedido confirmado";
                mensagem = "O pedido #" + pedido.getId() + " foi aceito! Em breve começaremos o preparo.";
            }
            case EM_PREPARO -> {
                titulo = "Pedido em preparo";
                mensagem = "Estamos preparando o pedido #" + pedido.getId() + ".";
            }
            case SAIU_PARA_ENTREGA -> {
                titulo = "Saiu para entrega";
                mensagem = "O pedido #" + pedido.getId() + " saiu com o entregador e está a caminho!";
            }
            case ENTREGUE -> {
                titulo = "Pedido entregue";
                mensagem = "O pedido #" + pedido.getId() + " foi entregue. Obrigado por escolher o Chama Delivery!";
            }
            case CANCELADO -> {
                titulo = "Pedido cancelado";
                mensagem = "O pedido #" + pedido.getId() +
                        " foi cancelado. Confira a situação do pagamento em Meus pedidos.";
            }
            case PAGAMENTO_ESTORNADO -> {
                titulo = "Pagamento estornado";
                mensagem = "O estorno do pagamento do pedido #" + pedido.getId() +
                        " foi registrado. Confira a devolução com o meio de pagamento.";
            }
            default -> { return; }
        }

        NotificacaoCliente n = new NotificacaoCliente();
        n.setUsuario(pedido.getUsuario());
        n.setPedido(pedido);
        n.setTipo(tipo);
        n.setTitulo(titulo);
        n.setMensagem(mensagem);
        n.setCriadaEm(LocalDateTime.now());
        n.setStatusEmail(emailAtivo ? StatusEmailNotificacao.PENDENTE : StatusEmailNotificacao.DESATIVADO);
        notificacoes.saveAndFlush(n);
    }
}
