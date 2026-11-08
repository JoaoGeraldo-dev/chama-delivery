package com.chamadelivery.backend.service;

import com.chamadelivery.backend.dto.*;
import com.chamadelivery.backend.model.*;
import com.chamadelivery.backend.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
public class MotoboyService {
    private final UsuarioRepository usuarios;
    private final PedidoRepository pedidos;
    private final PedidoService pedidoService;
    private final PasswordEncoder encoder;
    private NotificacoesService notificacoes;
    @org.springframework.beans.factory.annotation.Autowired
    public void setNotificacoes(NotificacoesService notificacoes) { this.notificacoes = notificacoes; }

    public MotoboyService(UsuarioRepository usuarios, PedidoRepository pedidos,
                          PedidoService pedidoService, PasswordEncoder encoder) {
        this.usuarios = usuarios;
        this.pedidos = pedidos;
        this.pedidoService = pedidoService;
        this.encoder = encoder;
    }

    @Transactional(readOnly = true)
    public List<EntregadorResponseDTO> listar() {
        return usuarios.findByRoleOrderByNomeAsc(Role.ENTREGADOR).stream()
                .map(u -> new EntregadorResponseDTO(u.getId(), u.getNome(), u.getEmail()))
                .toList();
    }

    @Transactional
    public EntregadorResponseDTO cadastrar(EntregadorCadastroDTO dto) {
        String email = dto.getEmail().strip().toLowerCase(Locale.ROOT);
        if (usuarios.existsByEmail(email))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "E-mail já cadastrado");
        Usuario u = new Usuario();
        u.setNome(dto.getNome().strip());
        u.setEmail(email);
        u.setSenha(encoder.encode(dto.getSenha()));
        u.setRole(Role.ENTREGADOR);
        Usuario salvo = usuarios.save(u);
        return new EntregadorResponseDTO(salvo.getId(), salvo.getNome(), salvo.getEmail());
    }

    @Transactional
    public PedidoResponseDTO atribuir(Long pedidoId, Long entregadorId) {
        Pedido p = pedidos.findByIdForUpdate(pedidoId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado"));
        if (p.getStatus() != PedidoStatus.CONFIRMADO && p.getStatus() != PedidoStatus.EM_PREPARO)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Atribuição permitida somente para pedidos confirmados ou em preparo");
        if (p.getEnderecoEntrega() == null || p.getEnderecoEntrega().isBlank())
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Esse pedido não possui endereço de entrega");
        Usuario entregador = usuarios.findById(entregadorId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Motoboy não encontrado"));
        if (entregador.getRole() != Role.ENTREGADOR)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Usuário não é motoboy");
        p.setEntregador(entregador);
        p.setDataAtribuicaoEntrega(LocalDateTime.now());
        pedidos.saveAndFlush(p);
        return pedidoService.buscarPorId(pedidoId, entregador.getEmail(), true);
    }

    @Transactional(readOnly = true)
    public List<PedidoResponseDTO> minhasEntregas(String email) {
        Usuario u = usuarios.findByEmail(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sessão inválida"));
        if (u.getRole() != Role.ENTREGADOR)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso exclusivo do entregador");
        return pedidos.findByEntregadorIdAndStatusNotOrderByDataCriacaoDesc(u.getId(), PedidoStatus.CANCELADO)
                .stream().map(p -> pedidoService.buscarPorId(p.getId(), email, true)).toList();
    }

    @Transactional
    public PedidoResponseDTO confirmarEntrega(Long id, String email, ConfirmarEntregaDTO dto) {
        Pedido p = pedidos.findByIdForUpdate(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Entrega não encontrada"));
        if (p.getEntregador() == null || !p.getEntregador().getEmail().equals(email))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Entrega não encontrada");
        if (p.getStatus() != PedidoStatus.SAIU_PARA_ENTREGA)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Somente pedido que saiu para entrega pode ser concluído");
        boolean alcool = p.getItens().stream().anyMatch(i -> i.getProduto().isRestritoMaioridade());
        if (alcool && (dto == null || !dto.documentoEIdadeConferidos()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Confira documento e maioridade do destinatário antes de entregar bebida alcoólica");
        // Para dinheiro/cartão, a confirmação do motoboy registra o pagamento na mesma transação.
        if ((p.getFormaPagamento() == FormaPagamento.PIX || p.getFormaPagamento() == FormaPagamento.MERCADO_PAGO ||
            p.getFormaPagamento() == FormaPagamento.MERCADO_PAGO_PIX) && p.getStatusPagamento() != StatusPagamento.PAGO)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Pix ainda não confirmado; entrega bloqueada");
        if ((p.getFormaPagamento() == FormaPagamento.DINHEIRO ||
             p.getFormaPagamento() == FormaPagamento.CARTAO_ENTREGA) &&
             p.getStatusPagamento() == StatusPagamento.PENDENTE_NA_ENTREGA) {
            if (dto == null || !dto.pagamentoRecebido())
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Confirme o recebimento do dinheiro ou cartão antes de concluir a entrega");
            p.setStatusPagamento(StatusPagamento.PAGO);
            p.setPagamentoEm(LocalDateTime.now());
        }
        p.setMaioridadeVerificadaEntrega(alcool ? true : null);
        p.setDataEntregaConfirmada(LocalDateTime.now());
        p.setStatus(PedidoStatus.ENTREGUE);
        pedidos.saveAndFlush(p);
        if (notificacoes != null) {
            if (p.getStatusPagamento() == StatusPagamento.PAGO &&
                    (p.getFormaPagamento() == FormaPagamento.DINHEIRO ||
                     p.getFormaPagamento() == FormaPagamento.CARTAO_ENTREGA))
                notificacoes.registrar(p, TipoNotificacao.PAGAMENTO_APROVADO);
            notificacoes.registrar(p, TipoNotificacao.ENTREGUE);
        }
        return pedidoService.buscarPorId(id, email, true);
    }
}
