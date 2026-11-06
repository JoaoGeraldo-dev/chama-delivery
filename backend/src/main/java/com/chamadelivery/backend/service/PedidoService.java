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
        if (body.formaPagamento() == FormaPagamento.MERCADO_PAGO)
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
            pedido.getFormaPagamento() == FormaPagamento.MERCADO_PAGO)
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
        List<ItemPedido> itens = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (var entrada : quantidades.entrySet()) {
            Produto produto = produtos.findByIdForUpdate(entrada.getKey()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Produto não encontrado"));
            int quantidade = entrada.getValue();
            // Confere TODOS os produtos também na API: UI/Postman não podem contornar a regra.
            if (produto.isRestritoMaioridade() && !UsuarioService.maiorDeIdade(usuario.getDataNascimento())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Bebidas alcoólicas são exclusivas para maiores de 18 anos: " + produto.getNome());
            }
            if (!Boolean.TRUE.equals(produto.getAtivo()) || produto.getPreco() == null || produto.getPreco().signum() < 0)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Produto indisponível");
            if (produto.getEstoque() == null || produto.getEstoque() < quantidade)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Estoque insuficiente: " + produto.getNome());
            ItemPedido item = new ItemPedido();
            item.setPedido(pedido); item.setProduto(produto);
            item.setQuantidade(quantidade); item.setPrecoUnitario(produto.getPreco());
            item.setCustoUnitario(produto.getCustoUnitario());
            itens.add(item);
            total = total.add(produto.getPreco().multiply(BigDecimal.valueOf(quantidade)));
            produto.setEstoque(produto.getEstoque() - quantidade);
        }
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
            Map<Long,Integer> devolver = pedido.getItens().stream().collect(Collectors.toMap(
                i -> i.getProduto().getId(), ItemPedido::getQuantidade, Integer::sum));
            for (var e : new TreeMap<>(devolver).entrySet()) {
                Produto produto = produtos.findByIdForUpdate(e.getKey()).orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.NOT_FOUND, "Produto do pedido não encontrado"));
                produto.setEstoque(Math.addExact(produto.getEstoque(), e.getValue()));
            }
        } else {
            if ((pedido.getFormaPagamento() == FormaPagamento.PIX ||
                 pedido.getFormaPagamento() == FormaPagamento.MERCADO_PAGO) &&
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
