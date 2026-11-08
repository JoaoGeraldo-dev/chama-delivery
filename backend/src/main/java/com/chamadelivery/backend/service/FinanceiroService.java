package com.chamadelivery.backend.service;

import com.chamadelivery.backend.model.*;
import com.chamadelivery.backend.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.*;

@Service
public class FinanceiroService {
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);
    private final PedidoRepository pedidos;
    private final ProdutoRepository produtos;
    private final CompraEstoqueRepository compras;

    public FinanceiroService(PedidoRepository pedidos, ProdutoRepository produtos, CompraEstoqueRepository compras) {
        this.pedidos = pedidos; this.produtos = produtos; this.compras = compras;
    }

    public record CompraRequest(Long produtoId, Integer quantidade, BigDecimal custoUnitario) {}
    public record CustoRequest(BigDecimal custoUnitario) {}
    public record ProdutoCusto(Long id, String nome, Integer estoque, BigDecimal custoUnitario) {}
    public record MesDados(String mes, BigDecimal recebido, BigDecimal vendasProdutos,
                           BigDecimal freteRecebido, BigDecimal gastoEstoque, BigDecimal custoVendido,
                           BigDecimal lucroBruto, int pedidosPagos, boolean custosIncompletos) {}
    public record Resumo(String mes, MesDados atual, List<MesDados> ultimosSeisMeses,
                         List<CompraEstoque> comprasDoMes) {}

    private YearMonth parseMes(String entrada) {
        if (entrada == null || entrada.isBlank()) return YearMonth.now();
        try { return YearMonth.parse(entrada); }
        catch (DateTimeParseException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o mês no formato AAAA-MM");
        }
    }

    private static BigDecimal validacaoCusto(BigDecimal custo) {
        if (custo == null || custo.signum() < 0 || custo.scale() > 2 ||
            custo.compareTo(new BigDecimal("9999999.99")) > 0)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Custo unitário inválido");
        return custo.setScale(2);
    }

    @Transactional(readOnly=true)
    public List<ProdutoCusto> listarProdutos() {
        return produtos.findAllByOrderByNomeAsc().stream()
                .filter(p -> !p.isCombo()) // kits são virtuais; custo e compra ocorrem nas bebidas físicas
                .map(p -> new ProdutoCusto(p.getId(), p.getNome(), p.getEstoque(), p.getCustoUnitario()))
                .toList();
    }

    /** Custo inicial do estoque já existente não é tratado como nova compra ou despesa do mês. */
    @Transactional
    public ProdutoCusto definirCusto(Long id, CustoRequest req) {
        BigDecimal custo = validacaoCusto(req == null ? null : req.custoUnitario());
        Produto produto = produtos.findByIdForUpdate(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Produto não encontrado"));
        if (produto.isCombo()) throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O custo do combo é calculado a partir dos seus componentes");
        produto.setCustoUnitario(custo);
        produtos.saveAndFlush(produto);
        return new ProdutoCusto(id, produto.getNome(), produto.getEstoque(), custo);
    }

    /** Registra a saída de caixa e adiciona estoque numa unica transacao/lock. */
    @Transactional
    public CompraEstoque registrarCompra(CompraRequest req) {
        if (req == null || req.produtoId() == null || req.quantidade() == null ||
            req.quantidade() <= 0 || req.quantidade() > 1_000_000)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Produto e quantidade positiva são obrigatórios");
        BigDecimal custo = validacaoCusto(req.custoUnitario());
        Produto produto = produtos.findByIdForUpdate(req.produtoId()).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Produto não encontrado"));
        if (produto.isCombo()) throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Registre compras das bebidas componentes, não de combos virtuais");
        int estoqueAntigo = produto.getEstoque();
        int estoqueNovo;
        try { estoqueNovo = Math.addExact(estoqueAntigo, req.quantidade()); }
        catch (ArithmeticException ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Estoque excede limite"); }
        if (estoqueNovo > 100_000_000)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Estoque excede limite");
        BigDecimal custoAnterior = produto.getCustoUnitario();
        // Média ponderada do estoque se ambos os custos são conhecidos.
        BigDecimal custoMedio = estoqueAntigo > 0 && custoAnterior != null
                ? custoAnterior.multiply(BigDecimal.valueOf(estoqueAntigo))
                   .add(custo.multiply(BigDecimal.valueOf(req.quantidade())))
                   .divide(BigDecimal.valueOf(estoqueNovo), 2, RoundingMode.HALF_UP)
                : custo;
        produto.setCustoUnitario(custoMedio);
        produto.setEstoque(estoqueNovo);
        produtos.saveAndFlush(produto);

        CompraEstoque compra = new CompraEstoque();
        compra.setProdutoId(produto.getId());
        compra.setProdutoNome(produto.getNome());
        compra.setQuantidade(req.quantidade());
        compra.setCustoUnitario(custo);
        compra.setTotal(custo.multiply(BigDecimal.valueOf(req.quantidade())).setScale(2));
        compra.setDataCompra(LocalDateTime.now());
        return compras.saveAndFlush(compra);
    }

    @Transactional(readOnly=true)
    public Resumo resumo(String mesTexto) {
        YearMonth selecionado = parseMes(mesTexto);
        YearMonth primeiro = selecionado.minusMonths(5);
        LocalDateTime inicio = primeiro.atDay(1).atStartOfDay();
        LocalDateTime fim = selecionado.plusMonths(1).atDay(1).atStartOfDay();
        List<Pedido> vendas = pedidos.buscarPagosNoIntervalo(StatusPagamento.PAGO, inicio, fim);
        List<CompraEstoque> entradas = compras.findByDataCompraGreaterThanEqualAndDataCompraLessThanOrderByDataCompraDesc(inicio, fim);
        Map<YearMonth, List<Pedido>> porMes = new HashMap<>();
        for (Pedido p : vendas) {
            if (p.getStatus() == PedidoStatus.CANCELADO) continue;
            LocalDateTime data = p.getPagamentoEm() != null ? p.getPagamentoEm() : p.getDataCriacao();
            porMes.computeIfAbsent(YearMonth.from(data), k -> new ArrayList<>()).add(p);
        }
        Map<YearMonth, List<CompraEstoque>> comprasPorMes = new HashMap<>();
        for (CompraEstoque c : entradas) {
            comprasPorMes.computeIfAbsent(YearMonth.from(c.getDataCompra()), k -> new ArrayList<>()).add(c);
        }
        List<MesDados> serie = new ArrayList<>();
        for (int i=0; i<6; i++) {
            YearMonth mes = primeiro.plusMonths(i);
            List<Pedido> pagas = porMes.getOrDefault(mes, List.of());
            BigDecimal recebido=ZERO, produtosTotal=ZERO, frete=ZERO, cmv=ZERO;
            boolean custoFaltando=false;
            for (Pedido pedido : pagas) {
                recebido=recebido.add(pedido.getTotal());
                BigDecimal valorProdutos = pedido.getSubtotal() == null
                        ? pedido.getTotal().subtract(pedido.getFrete() == null ? ZERO : pedido.getFrete())
                        : pedido.getSubtotal();
                produtosTotal=produtosTotal.add(valorProdutos);
                frete=frete.add(pedido.getFrete() == null ? ZERO : pedido.getFrete());
                for (ItemPedido item : pedido.getItens()) {
                    if (item.getCustoUnitario() == null) custoFaltando=true;
                    else cmv=cmv.add(item.getCustoUnitario().multiply(BigDecimal.valueOf(item.getQuantidade())));
                }
            }
            BigDecimal gasto=ZERO;
            for (CompraEstoque c : comprasPorMes.getOrDefault(mes, List.of())) gasto=gasto.add(c.getTotal());
            serie.add(new MesDados(mes.toString(), recebido, produtosTotal, frete, gasto,
                    custoFaltando ? null : cmv, custoFaltando ? null : produtosTotal.subtract(cmv),
                    pagas.size(), custoFaltando));
        }
        List<CompraEstoque> entradasMes = comprasPorMes.getOrDefault(selecionado, List.of());
        return new Resumo(selecionado.toString(), serie.get(5), serie, entradasMes);
    }
}
