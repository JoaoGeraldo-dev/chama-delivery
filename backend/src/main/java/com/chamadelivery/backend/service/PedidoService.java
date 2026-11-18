package com.chamadelivery.backend.service;
import com.chamadelivery.backend.repository.*;
import com.chamadelivery.backend.dto.*;
import com.chamadelivery.backend.model.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
@Service
public class PedidoService {
    private final PedidoRepository pedidos;
    private final ProdutoRepository produtos;
    private final UsuarioRepository usuarios;
    private final EntregaService entregas;
    private final AsaasSandboxService asaas;
    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;
    private NotificacoesService notificacoes;

    @org.springframework.beans.factory.annotation.Autowired
    public void setNotificacoes(NotificacoesService notificacoes) { this.notificacoes = notificacoes; }
    private void avisar(Pedido p, TipoNotificacao tipo) {
        if (notificacoes != null) notificacoes.registrar(p, tipo);
    }
    public PedidoService(PedidoRepository pedidos, ProdutoRepository produtos, UsuarioRepository usuarios,
                         EntregaService entregas, AsaasSandboxService asaas) {
        this.pedidos = pedidos; this.produtos = produtos; this.usuarios = usuarios; this.entregas=entregas; this.asaas=asaas;
    }
    private Usuario usuarioPorEmail(String email) {
        return usuarios.findByEmail(email).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado"));
    }
    private Pedido pedidoPorId(Long id) {
        return pedidos.findById(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado"));
    }
    private PedidoResponseDTO resposta(Pedido pedido) {
        List<ItemPedidoResponseDTO> itens = pedido.getItens().stream()
                .map(i -> new ItemPedidoResponseDTO(i.getId(), i.getProduto().getId(), i.getProduto().getNome(), i.getQuantidade(), i.getPrecoUnitario()))
                .toList();
        return new PedidoResponseDTO(pedido.getId(), pedido.getStatus(), pedido.getDataCriacao(), pedido.getTotal(), itens,
                pedido.getSubtotal() == null ? pedido.getTotal() : pedido.getSubtotal(),
                pedido.getFrete() == null ? BigDecimal.ZERO : pedido.getFrete(),
                pedido.getEnderecoEntrega(),
                pedido.getEntregador() == null ? null : pedido.getEntregador().getId(),
                pedido.getEntregador() == null ? null : pedido.getEntregador().getNome(),
                pedido.getDataEntregaConfirmada(),
                pedido.getItens().stream().anyMatch(i -> i.getProduto().isRestritoMaioridade()),
                pedido.getFormaPagamento(), pedido.getStatusPagamento(), pedido.getTrocoPara());
    }
    @Transactional
    public PedidoResponseDTO criar(String email, PedidoRequestDTO dto) {
        return criarInterno(email,dto,null);
    }
    @Transactional
    public PedidoResponseDTO checkoutTeste(String email, CheckoutRequestDTO body) {
        if (body == null || body.getEnderecoId() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Selecione um endereço");
        PedidoRequestDTO dto=new PedidoRequestDTO(); dto.setItens(body.getItens());
        return criarInterno(email,dto,body.getEnderecoId());
    }
    @Transactional
    public PedidoResponseDTO checkoutPagamento(String email, CheckoutPagamentoDTO body) {
        if (body == null || body.enderecoId() == null || body.formaPagamento() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Endereço e pagamento são obrigatórios");
        // Bloqueio no usuário serializa reenvios do mesmo checkout, sem impedir compras de outros clientes.
        Usuario comprador = usuarios.findByEmailForUpdate(email).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Usuário não encontrado"));
        String token;
        try { token = UUID.fromString(body.checkoutToken()).toString(); }
        catch (Exception error) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Identificador do checkout inválido"); }
        Optional<Pedido> existente = pedidos.findByUsuarioIdAndCheckoutToken(comprador.getId(), token);
        if (existente.isPresent()) return resposta(existente.get());
        // Um Pix só poderá ser solicitado quando o provedor estiver conectado no Sandbox.
        if (body.formaPagamento() == FormaPagamento.MERCADO_PAGO ||
            body.formaPagamento() == FormaPagamento.MERCADO_PAGO_PIX)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Use /pedidos/checkout-mercadopago para pagamento online");
        if (body.formaPagamento() == FormaPagamento.PIX && !asaas.habilitado())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Pix Sandbox não configurado. Escolha dinheiro ou cartão na entrega.");
        if (body.formaPagamento() != FormaPagamento.DINHEIRO && body.trocoPara() != null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Troco só é permitido para dinheiro");
        PedidoRequestDTO dto = new PedidoRequestDTO(); dto.setItens(body.itens());
        PedidoResponseDTO criado = criarInterno(email, dto, body.enderecoId());
        Pedido pedido = pedidos.findByIdForUpdate(criado.getId()).orElseThrow();
        if (body.formaPagamento() == FormaPagamento.DINHEIRO && body.trocoPara() != null &&
            (body.trocoPara().scale() > 2 || body.trocoPara().compareTo(pedido.getTotal()) < 0 ||
            body.trocoPara().compareTo(new BigDecimal("1000000")) >= 0))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Valor de troco inválido");
        pedido.setCheckoutToken(token);
        pedido.setFormaPagamento(body.formaPagamento());
        pedido.setStatusPagamento(body.formaPagamento() == FormaPagamento.PIX ?
            StatusPagamento.AGUARDANDO_PIX : StatusPagamento.PENDENTE_NA_ENTREGA);
        pedido.setTrocoPara(body.formaPagamento() == FormaPagamento.DINHEIRO ? body.trocoPara() : null);
        // A transação faz rollback de pedido + estoque quando o troco é inválido.
        return resposta(pedidos.saveAndFlush(pedido));
    }

    @Transactional
    public PedidoResponseDTO marcarPagoNaEntrega(Long id) {
        Pedido pedido = pedidos.findByIdForUpdate(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND,"Pedido não encontrado"));
        if (pedido.getFormaPagamento() == null || pedido.getFormaPagamento() == FormaPagamento.PIX ||
            pedido.getFormaPagamento() == FormaPagamento.MERCADO_PAGO ||
            pedido.getFormaPagamento() == FormaPagamento.MERCADO_PAGO_PIX)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Pagamento não pode ser confirmado manualmente neste pedido");
        if (pedido.getStatus() == PedidoStatus.CANCELADO)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Pedido cancelado");
        if (pedido.getStatusPagamento() == StatusPagamento.PAGO) return resposta(pedido);
        if (pedido.getStatusPagamento() != StatusPagamento.PENDENTE_NA_ENTREGA)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Status de pagamento inválido");
        // O ADMIN deve confirmar o recebimento real na maquininha ou do dinheiro.
        pedido.setStatusPagamento(StatusPagamento.PAGO);
        pedido.setPagamentoEm(LocalDateTime.now());
        PedidoResponseDTO dto = resposta(pedidos.saveAndFlush(pedido));
        avisar(pedido, TipoNotificacao.PAGAMENTO_APROVADO);
        return dto;
    }

    private PedidoResponseDTO criarInterno(String email, PedidoRequestDTO dto, Long enderecoId) {
        Usuario usuario = usuarioPorEmail(email);
        // Segurança em profundidade: a loja é exclusiva de CLIENTE, inclusive na API.
        // O painel ADMIN e os motoboys não podem contornar as regras pelo Postman.
        if (usuario.getRole() != Role.CLIENTE)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Somente clientes podem criar pedidos");
        if (dto == null || dto.getItens() == null || dto.getItens().isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Pedido precisa de itens");
        // Consolidar produtos repetidos antes de descontar estoque; ordenar locks evita deadlocks simples.
        Map<Long, Integer> quantidades = new TreeMap<>();
        for (ItemPedidoRequestDTO item : dto.getItens()) {
            if (item == null || item.getProdutoId() == null || item.getQuantidade() == null || item.getQuantidade() <= 0)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Produto e quantidade positiva são obrigatórios");
            try { quantidades.merge(item.getProdutoId(), item.getQuantidade(), Math::addExact); }
            catch (ArithmeticException ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantidade inválida"); }
        }
        Pedido pedido = new Pedido();
        pedido.setUsuario(usuario);
        pedido.setStatus(PedidoStatus.PENDENTE);
        pedido.setDataCriacao(LocalDateTime.now());
        // Levantamento da receita ANTES de consumir estoque, incluindo produtos vendidos avulsos.
        // Quantidades de uma mesma bebida são somadas mesmo se ela aparecer em combos diferentes.
        Map<Long, Produto> catalogo = new TreeMap<>();
        Map<Long, Integer> consumos = new TreeMap<>();
        for (var entrada : quantidades.entrySet()) {
            Produto produto = produtos.findById(entrada.getKey()).orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.NOT_FOUND, "Produto não encontrado"));
            catalogo.put(entrada.getKey(), produto);
            int quantidade = entrada.getValue();
            if (!Boolean.TRUE.equals(produto.getAtivo()) || produto.getPreco() == null ||
                    produto.getPreco().signum() < 0)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Produto indisponível");
            if (produto.isRestritoMaioridade() && !UsuarioService.maiorDeIdade(usuario.getDataNascimento()))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Produto exclusivo para maiores de 18 anos: " + produto.getNome());
            if (produto.isCombo()) {
                if (produto.getComboComponentes() == null || produto.getComboComponentes().size() < 2)
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Combo sem composição válida");
                for (ComboComponente parte : produto.getComboComponentes()) {
                    int unid;
                    try { unid = Math.multiplyExact(quantidade, parte.getQuantidade());
                          consumos.merge(parte.getProduto().getId(), unid, Math::addExact); }
                    catch (ArithmeticException ex) {throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantidade excessiva");}
                }
            } else {
                try { consumos.merge(produto.getId(), quantidade, Math::addExact); }
                catch (ArithmeticException ex) {throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantidade excessiva");}
            }
        }
        // Locks sobre todas as bebidas físicas em ordem crescente: evita venda concorrente e estoque negativo.
        Map<Long, Produto> bloqueados = new TreeMap<>();
        for (var consumo : consumos.entrySet()) {
            Produto p = produtos.findByIdForUpdate(consumo.getKey()).orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.NOT_FOUND, "Bebida não encontrada"));
            // A leitura anterior pode ter criado um snapshot REPEATABLE READ no MySQL.
            // Recarregar COM lock faz uma current read (FOR UPDATE), evitando estoque antigo
            // na segunda transacao concorrente. Nunca usar refresh simples aqui.
            if (entityManager != null)
                entityManager.refresh(p, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
            if (p.isCombo() || !Boolean.TRUE.equals(p.getAtivo()) || p.getEstoque() == null)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Produto indisponível: " + p.getNome());
            // Guarda final NO BANCO: mesmo duas transações concorrentes só podem
            // decrementar se ainda existir estoque suficiente após a espera pelo lock.
            int linhasAfetadas = produtos.debitarEstoqueSeDisponivel(p.getId(), consumo.getValue());
            if (linhasAfetadas != 1)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Estoque insuficiente: " + p.getNome());
            // UPDATE JPQL ignora o contexto de persistência; sincronizar a entidade
            // gerenciada evita uma escrita posterior baseada no valor antigo.
            if (entityManager != null)
                entityManager.refresh(p, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
            bloqueados.put(p.getId(), p);
        }
        List<ItemPedido> itens = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (var entrada : quantidades.entrySet()) {
            Produto produto = catalogo.get(entrada.getKey());
            int quantidade = entrada.getValue();
            ItemPedido item = new ItemPedido();
            item.setPedido(pedido); item.setProduto(produto);
            item.setQuantidade(quantidade); item.setPrecoUnitario(produto.getPreco());
            item.setCustoUnitario(produto.getCustoUnitario());
            if (produto.isCombo()) {
                for (ComboComponente parte : produto.getComboComponentes()) {
                    ItemPedidoComponente foto = new ItemPedidoComponente();
                    foto.setItemPedido(item);
                    foto.setProduto(bloqueados.get(parte.getProduto().getId()));
                    foto.setQuantidade(Math.multiplyExact(quantidade, parte.getQuantidade()));
                    item.getComponentes().add(foto);
                }
            }
            itens.add(item);
            total = total.add(produto.getPreco().multiply(BigDecimal.valueOf(quantidade)));
        }
        // Estoque já foi debitado via UPDATE condicional no banco, sem dupla baixa.
        pedido.setItens(itens);
        pedido.setSubtotal(total);
        if (enderecoId != null) {
            Endereco endereco = entregas.meuEndereco(email,enderecoId);
            BigDecimal frete = entregas.fretePara(endereco);
            pedido.setFrete(frete);
            pedido.setEnderecoEntrega(EntregaService.resumoEndereco(endereco));
            pedido.setTotal(total.add(frete));
        } else {
            pedido.setFrete(BigDecimal.ZERO);
            pedido.setTotal(total);
        }
        return resposta(pedidos.saveAndFlush(pedido));
    }
    @Transactional(readOnly = true)
    public List<PedidoResponseDTO> listarMeusPedidos(String email) {
        return pedidos.findByUsuarioIdOrderByDataCriacaoDesc(usuarioPorEmail(email).getId())
                .stream().map(this::resposta).toList();
    }
    @Transactional(readOnly = true)
    public PedidoResponseDTO buscarPorId(Long id, String email, boolean admin) {
        Pedido pedido = pedidoPorId(id);
        if (!admin && !pedido.getUsuario().getEmail().equals(email))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado");
        return resposta(pedido);
    }
    @Transactional(readOnly = true)
    public List<PedidoResponseDTO> listarTodos() {
        return pedidos.findAllByOrderByDataCriacaoDesc().stream().map(this::resposta).toList();
    }
    @Transactional
    public PedidoResponseDTO atualizarStatus(Long id, PedidoStatus destino) {
        Pedido pedido = pedidos.findByIdForUpdate(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado"));
        PedidoStatus atual = pedido.getStatus();
        if (atual == destino) return resposta(pedido);
        if (atual == PedidoStatus.ENTREGUE || atual == PedidoStatus.CANCELADO)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Pedido finalizado não pode mudar de status");
        if (destino == PedidoStatus.CANCELADO) {
            // Repõe estoque uma única vez; status CANCELADO impede cancelamento repetido.
            Map<Long,Integer> devolver = new TreeMap<>();
            for (ItemPedido item : pedido.getItens()) {
                if (item.getComponentes() != null && !item.getComponentes().isEmpty()) {
                    for (ItemPedidoComponente parte : item.getComponentes())
                        devolver.merge(parte.getProduto().getId(), parte.getQuantidade(), Math::addExact);
                } else if (!item.getProduto().isCombo()) {
                    devolver.merge(item.getProduto().getId(), item.getQuantidade(), Math::addExact);
                } else {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Combo antigo sem fotografia de estoque. Revisão manual necessária");
                }
            }
            for (var e : new TreeMap<>(devolver).entrySet()) {
                Produto produto = produtos.findByIdForUpdate(e.getKey()).orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.NOT_FOUND, "Produto do pedido não encontrado"));
                produto.setEstoque(Math.addExact(produto.getEstoque(), e.getValue()));
            }
        } else {
            if ((pedido.getFormaPagamento() == FormaPagamento.PIX ||
                 pedido.getFormaPagamento() == FormaPagamento.MERCADO_PAGO ||
                 pedido.getFormaPagamento() == FormaPagamento.MERCADO_PAGO_PIX) &&
                pedido.getStatusPagamento() != StatusPagamento.PAGO)
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Aguarde a confirmação do Pix");
            // Quem confirma a chegada é somente o entregador atribuído, após a checagem necessária.
            if (destino == PedidoStatus.ENTREGUE)
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Entrega só pode ser confirmada pelo entregador atribuído");
            if (destino == PedidoStatus.SAIU_PARA_ENTREGA && pedido.getEntregador() == null)
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Atribua um motoboy antes de enviar o pedido para entrega");
            if (destino == PedidoStatus.SAIU_PARA_ENTREGA &&
                    (pedido.getEnderecoEntrega() == null || pedido.getEnderecoEntrega().isBlank()))
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Pedido antigo sem endereço não pode iniciar entrega");
            PedidoStatus esperado = switch (atual) {
                case PENDENTE -> PedidoStatus.CONFIRMADO;
                case CONFIRMADO -> PedidoStatus.EM_PREPARO;
                case EM_PREPARO -> PedidoStatus.SAIU_PARA_ENTREGA;
                case SAIU_PARA_ENTREGA -> PedidoStatus.ENTREGUE;
                default -> null;
            };
            if (destino != esperado)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Transição de status inválida");
        }
        if (destino == PedidoStatus.CANCELADO && pedido.getStatusPagamento() != null) {
            pedido.setStatusPagamento(
                    pedido.getStatusPagamento() == StatusPagamento.PAGO ||
                    pedido.getStatusPagamento() == StatusPagamento.REEMBOLSO_PENDENTE
                    ? StatusPagamento.REEMBOLSO_PENDENTE : StatusPagamento.CANCELADO);
        }
        pedido.setStatus(destino);
        PedidoResponseDTO dto = resposta(pedidos.saveAndFlush(pedido));
        TipoNotificacao tipo = switch (destino) {
            case CONFIRMADO -> TipoNotificacao.PEDIDO_CONFIRMADO;
            case EM_PREPARO -> TipoNotificacao.EM_PREPARO;
            case SAIU_PARA_ENTREGA -> TipoNotificacao.SAIU_PARA_ENTREGA;
            case CANCELADO -> TipoNotificacao.CANCELADO;
            default -> null;
        };
        if (tipo != null) avisar(pedido, tipo);
        return dto;
    }
}
