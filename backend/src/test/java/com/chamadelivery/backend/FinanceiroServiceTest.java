package com.chamadelivery.backend;

import com.chamadelivery.backend.model.*;
import com.chamadelivery.backend.repository.*;
import com.chamadelivery.backend.service.FinanceiroService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FinanceiroServiceTest {
    private PedidoRepository pedidos;
    private ProdutoRepository produtos;
    private CompraEstoqueRepository compras;
    private FinanceiroService financeiro;

    @BeforeEach void configurar() {
        pedidos=mock(PedidoRepository.class);
        produtos=mock(ProdutoRepository.class);
        compras=mock(CompraEstoqueRepository.class);
        financeiro=new FinanceiroService(pedidos,produtos,compras);
        when(pedidos.buscarPagosNoIntervalo(eq(StatusPagamento.PAGO), any(), any())).thenReturn(List.of());
        when(compras.findByDataCompraGreaterThanEqualAndDataCompraLessThanOrderByDataCompraDesc(any(),any()))
                .thenReturn(List.of());
    }

    private Pedido criarPedido(BigDecimal custo) {
        Pedido pedido = new Pedido();
        pedido.setId(21L);
        pedido.setStatus(PedidoStatus.ENTREGUE);
        pedido.setStatusPagamento(StatusPagamento.PAGO);
        pedido.setDataCriacao(LocalDateTime.of(2026,11,2,11,30));
        pedido.setPagamentoEm(LocalDateTime.of(2026,11,3,12,0));
        pedido.setSubtotal(new BigDecimal("60.00"));
        pedido.setFrete(new BigDecimal("5.00"));
        pedido.setTotal(new BigDecimal("65.00"));
        ItemPedido item = new ItemPedido();
        item.setQuantidade(6);item.setPrecoUnitario(new BigDecimal("10.00"));
        item.setCustoUnitario(custo);
        pedido.setItens(List.of(item));
        return pedido;
    }

    @Test void separaRecebimentoFreteComprasELucroBruto() {
        when(pedidos.buscarPagosNoIntervalo(eq(StatusPagamento.PAGO), any(), any()))
                .thenReturn(List.of(criarPedido(new BigDecimal("5.00"))));
        CompraEstoque compra=new CompraEstoque();compra.setDataCompra(LocalDateTime.of(2026,11,1,8,0));
        compra.setTotal(new BigDecimal("50.00"));
        when(compras.findByDataCompraGreaterThanEqualAndDataCompraLessThanOrderByDataCompraDesc(any(),any()))
                .thenReturn(List.of(compra));
        var dados=financeiro.resumo("2026-11").atual();
        assertEquals(new BigDecimal("65.00"),dados.recebido());
        assertEquals(new BigDecimal("60.00"),dados.vendasProdutos());
        assertEquals(new BigDecimal("5.00"),dados.freteRecebido());
        assertEquals(new BigDecimal("50.00"),dados.gastoEstoque());
        assertEquals(new BigDecimal("30.00"),dados.custoVendido());
        assertEquals(new BigDecimal("30.00"),dados.lucroBruto());
        assertEquals(1,dados.pedidosPagos());
    }

    @Test void naoInventaLucroDePedidoAntigoSemCusto() {
        when(pedidos.buscarPagosNoIntervalo(eq(StatusPagamento.PAGO), any(), any()))
                .thenReturn(List.of(criarPedido(null)));
        var dados=financeiro.resumo("2026-11").atual();
        assertTrue(dados.custosIncompletos());
        assertNull(dados.custoVendido());
        assertNull(dados.lucroBruto());
    }

    @Test void compraAumentaEstoqueEMantemCustoMedioPonderado() {
        Produto produto=new Produto();produto.setId(1L);produto.setNome("Refrigerante");
        produto.setEstoque(4);produto.setCustoUnitario(new BigDecimal("5.00"));
        when(produtos.findByIdForUpdate(1L)).thenReturn(Optional.of(produto));
        when(compras.saveAndFlush(any(CompraEstoque.class))).thenAnswer(i->i.getArgument(0));
        var compra=financeiro.registrarCompra(new FinanceiroService.CompraRequest(1L,6,new BigDecimal("10.00")));
        assertEquals(10,produto.getEstoque());
        assertEquals(new BigDecimal("8.00"),produto.getCustoUnitario());
        assertEquals(new BigDecimal("60.00"),compra.getTotal());
        verify(produtos).findByIdForUpdate(1L);
    }

    @Test void custoDoEstoqueAntigoNaoRegistraCompraFicticia() {
        Produto produto=new Produto();produto.setId(1L);produto.setEstoque(4);produto.setNome("Refrigerante");
        when(produtos.findByIdForUpdate(1L)).thenReturn(Optional.of(produto));
        financeiro.definirCusto(1L,new FinanceiroService.CustoRequest(new BigDecimal("5.00")));
        assertEquals(new BigDecimal("5.00"),produto.getCustoUnitario());
        verifyNoInteractions(compras);
    }

    @Test void validaQuantidadeECusto() {
        assertThrows(ResponseStatusException.class,()->financeiro.registrarCompra(
                new FinanceiroService.CompraRequest(1L,-1,new BigDecimal("10.00"))));
        assertThrows(ResponseStatusException.class,()->financeiro.registrarCompra(
                new FinanceiroService.CompraRequest(1L,1,new BigDecimal("-2.00"))));
        assertThrows(ResponseStatusException.class,()->financeiro.resumo("invalido"));
    }
}
