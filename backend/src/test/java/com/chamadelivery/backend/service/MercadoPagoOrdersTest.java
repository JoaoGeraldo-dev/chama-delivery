package com.chamadelivery.backend.service;

import com.chamadelivery.backend.model.*;
import com.chamadelivery.backend.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MercadoPagoOrdersTest {
    private MercadoPagoApi api;
    private PedidoRepository repo;
    private MercadoPagoService service;
    private PedidoService pedidoService;
    private Pedido pedido;
    private final JsonMapper json = new JsonMapper();
    private static final String ID = "ORDTST01KS5AJ6HTK2HRQ3XJ3C2JCKP9";

    @BeforeEach void preparar() {
        api = mock(MercadoPagoApi.class);
        repo = mock(PedidoRepository.class);
        when(api.sandbox()).thenReturn(true);
        when(api.collectorId()).thenReturn("");
        pedidoService = mock(PedidoService.class);
        service = new MercadoPagoService(api, pedidoService, repo, mock(UsuarioRepository.class), true);
        pedido = new Pedido();
        pedido.setId(7L);
        pedido.setTotal(new BigDecimal("42.90"));
        pedido.setStatus(PedidoStatus.PENDENTE);
        pedido.setFormaPagamento(FormaPagamento.MERCADO_PAGO);
        pedido.setStatusPagamento(StatusPagamento.AGUARDANDO_MP);
        pedido.setMpPreferenciaId(ID);
        pedido.setMpCheckoutUrl("https://www.mercadopago.com.br/checkout/v1/redirect?order_id=" + ID);
        when(repo.findByIdForUpdate(7L)).thenReturn(Optional.of(pedido));
    }

    private void conciliar(String id, String orderId, String total, String paid,
                           String status, String detalhe, String moeda, String ref) throws Exception {
        String sample = """
          {"id":"%s","type":"online","currency":"%s","user_id":"3818300161",
           "external_reference":"%s","total_amount":"%s","total_paid_amount":"%s",
           "status":"%s","status_detail":"%s",
           "transactions":{"payments":[{"id":"PAY01M4V4XX5CXZ6KF1P3DEMX83VY",
           "status":"processed","status_detail":"accredited"}]}}
          """.formatted(orderId, moeda, ref, total, paid, status, detalhe);
        service.aplicarOrderVerificada(json.readTree(sample), id);
    }

    @Test void orderAprovadaMarcaPedidoPago() throws Exception {
        conciliar(ID, ID, "42.90", "42.90", "processed", "accredited", "BRL", "CHAMA-MP-7");
        assertEquals(StatusPagamento.PAGO, pedido.getStatusPagamento());
        assertEquals("PAY01M4V4XX5CXZ6KF1P3DEMX83VY", pedido.getMpPagamentoId());
        assertNotNull(pedido.getPagamentoEm());
    }
    @Test void ordemDeOutroIdNaoPaga() throws Exception {
        conciliar(ID, "ORDTST01DIFERENTE", "42.90", "42.90", "processed", "accredited", "BRL", "CHAMA-MP-7");
        assertEquals(StatusPagamento.AGUARDANDO_MP, pedido.getStatusPagamento());
    }
    @Test void valorIncorretoNaoPaga() throws Exception {
        conciliar(ID, ID, "42.90", "4.90", "processed", "accredited", "BRL", "CHAMA-MP-7");
        assertEquals(StatusPagamento.AGUARDANDO_MP, pedido.getStatusPagamento());
    }
    @Test void moedaIncorretaNaoPaga() throws Exception {
        conciliar(ID, ID, "42.90", "42.90", "processed", "accredited", "USD", "CHAMA-MP-7");
        assertEquals(StatusPagamento.AGUARDANDO_MP, pedido.getStatusPagamento());
    }
    @Test void pedidoCanceladoNaoEReativado() throws Exception {
        pedido.setStatus(PedidoStatus.CANCELADO);
        conciliar(ID, ID, "42.90", "42.90", "processed", "accredited", "BRL", "CHAMA-MP-7");
        assertEquals(StatusPagamento.REEMBOLSO_PENDENTE, pedido.getStatusPagamento());
    }
    @Test void statusEmProcessamentoNaoPaga() throws Exception {
        conciliar(ID, ID, "42.90", "42.90", "processing", "in_process", "BRL", "CHAMA-MP-7");
        assertEquals(StatusPagamento.AGUARDANDO_MP, pedido.getStatusPagamento());
    }
    @Test void orderDeOutroVendedorNaoPaga() throws Exception {
        when(api.collectorId()).thenReturn("99999999999");
        conciliar(ID, ID, "42.90", "42.90", "processed", "accredited", "BRL", "CHAMA-MP-7");
        assertEquals(StatusPagamento.AGUARDANDO_MP, pedido.getStatusPagamento());
    }
    @Test void orderSemCorrespondenciaComColunaNaoPaga() throws Exception {
        pedido.setMpPreferenciaId("ORDTST01OUTRAORDER");
        conciliar(ID, ID, "42.90", "42.90", "processed", "accredited", "BRL", "CHAMA-MP-7");
        assertEquals(StatusPagamento.AGUARDANDO_MP, pedido.getStatusPagamento());
    }
    @Test void orderExpiradaDevolveEstoquePeloCancelamentoDoPedido() throws Exception {
        conciliar(ID, ID, "42.90", "0.00", "canceled", "expired", "BRL", "CHAMA-MP-7");
        verify(pedidoService).atualizarStatus(7L, PedidoStatus.CANCELADO);
    }
    @Test void orderComPagamentoRecusadoCancelaReserva() throws Exception {
        conciliar(ID, ID, "42.90", "0.00", "failed", "rejected_by_issuer", "BRL", "CHAMA-MP-7");
        verify(pedidoService).atualizarStatus(7L, PedidoStatus.CANCELADO);
    }
    @Test void naoCancelaUmaVendaQueJaFoiPaga() throws Exception {
        pedido.setStatusPagamento(StatusPagamento.PAGO);
        conciliar(ID, ID, "42.90", "42.90", "failed", "failed", "BRL", "CHAMA-MP-7");
        verify(pedidoService, never()).atualizarStatus(anyLong(), any());
        assertEquals(StatusPagamento.PAGO, pedido.getStatusPagamento());
    }
    @Test void contestacaoTiraPedidoDoEstadoPago() throws Exception {
        pedido.setStatusPagamento(StatusPagamento.PAGO);
        conciliar(ID, ID, "42.90", "42.90", "charged_back", "in_process", "BRL", "CHAMA-MP-7");
        assertEquals(StatusPagamento.REEMBOLSO_PENDENTE, pedido.getStatusPagamento());
    }
    @Test void cancelamentoComValorDivergenteNaoDevolveEstoque() throws Exception {
        conciliar(ID, ID, "3.00", "0.00", "canceled", "expired", "BRL", "CHAMA-MP-7");
        verify(pedidoService, never()).atualizarStatus(anyLong(), any());
    }
    @Test void refundExigeConfirmacaoDoProvedor() throws Exception {
        pedido.setStatus(PedidoStatus.CANCELADO);
        pedido.setStatusPagamento(StatusPagamento.REEMBOLSO_PENDENTE);
        when(api.reembolsarOrder(eq(ID), anyString())).thenReturn(json.readTree("""
           {"id":"ORDTST01KS5AJ6HTK2HRQ3XJ3C2JCKP9","status":"processed","status_detail":"accredited"}
        """));
        assertEquals("REEMBOLSO_PENDENTE", service.reembolsar(7L).get("status"));
        assertEquals(StatusPagamento.REEMBOLSO_PENDENTE, pedido.getStatusPagamento());
    }
    @Test void refundConcluidoAtualizaPedido() throws Exception {
        pedido.setStatus(PedidoStatus.CANCELADO);
        pedido.setStatusPagamento(StatusPagamento.REEMBOLSO_PENDENTE);
        when(api.reembolsarOrder(eq(ID), anyString())).thenReturn(json.readTree("""
           {"id":"ORDTST01KS5AJ6HTK2HRQ3XJ3C2JCKP9","status":"refunded","status_detail":"refunded"}
        """));
        assertEquals("REEMBOLSADO", service.reembolsar(7L).get("status"));
        assertEquals(StatusPagamento.CANCELADO, pedido.getStatusPagamento());
    }
    @Test void idInvalidoERejeitado() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> MercadoPagoApi.validarOrderId("../../segredo"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }
}
