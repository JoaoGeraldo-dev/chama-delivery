package com.chamadelivery.backend.service;

import com.chamadelivery.backend.model.*;
import com.chamadelivery.backend.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MercadoPagoCancelamentoAdminTest {
    private static final String ID = "ORDTST01KS5AJ6HTK2HRQ3XJ3C2JCKP9";
    private final JsonMapper mapper = new JsonMapper();
    private MercadoPagoApi api;
    private PedidoRepository pedidos;
    private MercadoPagoService service;
    private Pedido pedido;

    @BeforeEach void preparar() {
        api=mock(MercadoPagoApi.class);
        pedidos=mock(PedidoRepository.class);
        service=new MercadoPagoService(api,mock(PedidoService.class),pedidos,
                mock(UsuarioRepository.class),true);
        pedido=new Pedido();
        pedido.setId(7L);
        pedido.setStatus(PedidoStatus.PENDENTE);
        pedido.setFormaPagamento(FormaPagamento.MERCADO_PAGO);
        pedido.setStatusPagamento(StatusPagamento.AGUARDANDO_MP);
        pedido.setMpPreferenciaId(ID);
        pedido.setTotal(new java.math.BigDecimal("42.90"));
        when(pedidos.findByIdForUpdate(7L)).thenReturn(Optional.of(pedido));
    }

    @Test void cancelaCobrancaRemotaAntesDeLiberarEstoque() throws Exception {
        when(api.consultarOrder(ID)).thenReturn(mapper.readTree("""
           {"id":"ORDTST01KS5AJ6HTK2HRQ3XJ3C2JCKP9", "status":"created", "external_reference":"CHAMA-MP-7", "currency":"BRL", "total_amount":"42.90"}
        """));
        when(api.cancelarOrder(eq(ID),anyString())).thenReturn(mapper.readTree("""
           {"id":"ORDTST01KS5AJ6HTK2HRQ3XJ3C2JCKP9", "status":"canceled"}
        """));
        assertDoesNotThrow(()->service.prepararCancelamentoAdmin(7L));
        verify(api).cancelarOrder(eq(ID),anyString());
    }

    @Test void pagamentoEmProcessamentoImpedeCancelamentoLocal() throws Exception {
        when(api.consultarOrder(ID)).thenReturn(mapper.readTree("""
           {"id":"ORDTST01KS5AJ6HTK2HRQ3XJ3C2JCKP9", "status":"processing", "external_reference":"CHAMA-MP-7", "currency":"BRL", "total_amount":"42.90"}
        """));
        ResponseStatusException error=assertThrows(ResponseStatusException.class,
                ()->service.prepararCancelamentoAdmin(7L));
        assertEquals(HttpStatus.CONFLICT,error.getStatusCode());
        verify(api,never()).cancelarOrder(anyString(),anyString());
    }

    @Test void cancelamentoRemotoNaoConfirmadoNaoProssegue() throws Exception {
        when(api.consultarOrder(ID)).thenReturn(mapper.readTree("""
           {"id":"ORDTST01KS5AJ6HTK2HRQ3XJ3C2JCKP9", "status":"created", "external_reference":"CHAMA-MP-7", "currency":"BRL", "total_amount":"42.90"}
        """));
        when(api.cancelarOrder(eq(ID),anyString())).thenReturn(mapper.readTree("""
           {"id":"ORDTST01KS5AJ6HTK2HRQ3XJ3C2JCKP9", "status":"processing"}
        """));
        ResponseStatusException error=assertThrows(ResponseStatusException.class,
                ()->service.prepararCancelamentoAdmin(7L));
        assertEquals(HttpStatus.BAD_GATEWAY,error.getStatusCode());
    }
}
