package com.chamadelivery.backend.service;

import com.chamadelivery.backend.model.*;
import com.chamadelivery.backend.repository.*;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MercadoPagoPaymentVerificationTest {
    private MercadoPagoApi api;
    private PedidoRepository repo;
    private MercadoPagoService service;
    private Pedido pedido;
    private final JsonMapper mapper=new JsonMapper();

    @BeforeEach void preparar() {
        api=mock(MercadoPagoApi.class);
        repo=mock(PedidoRepository.class);
        when(api.sandbox()).thenReturn(true);
        when(api.collectorId()).thenReturn("");
        service=new MercadoPagoService(api,mock(PedidoService.class),repo,mock(UsuarioRepository.class),true);
        pedido=new Pedido();pedido.setId(7L);pedido.setTotal(new BigDecimal("42.90"));
        pedido.setFormaPagamento(FormaPagamento.MERCADO_PAGO);
        pedido.setStatus(PedidoStatus.PENDENTE);
        pedido.setStatusPagamento(StatusPagamento.AGUARDANDO_MP);
        pedido.setMpPreferenciaId("pref_7");pedido.setMpCheckoutUrl("https://www.mercadopago.com.br/test");
        when(repo.findByIdForUpdate(7L)).thenReturn(Optional.of(pedido));
    }
    private void confirmar(String status,String amount,String ref) throws Exception {
        String json="{\"id\":9999,\"status\":\""+status+"\",\"transaction_amount\":"+amount+
            ",\"currency_id\":\"BRL\",\"external_reference\":\""+ref+"\"}";
        service.aplicarPagamentoVerificado(mapper.readTree(json),"9999");
    }
    @Test void aprovaPagamentoAutenticoDoPedido() throws Exception {
        confirmar("approved","42.90","CHAMA-MP-7");
        assertEquals(StatusPagamento.PAGO,pedido.getStatusPagamento());
        assertEquals("9999",pedido.getMpPagamentoId());
    }
    @Test void naoAprovaValorDiferente() throws Exception {
        confirmar("approved","3.90","CHAMA-MP-7");
        assertEquals(StatusPagamento.AGUARDANDO_MP,pedido.getStatusPagamento());
    }
    @Test void naoAprovaReferenciaDiferente() throws Exception {
        // O pagamento aponta para pedido 8, que NÃO existe no repositório simulado.
        // O backend deve responder 503 (para reprocessamento do webhook),
        // sem creditar indevidamente o pedido 7.
        ResponseStatusException excecao = assertThrows(ResponseStatusException.class,
                () -> confirmar("approved","42.90","CHAMA-MP-8"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, excecao.getStatusCode());
        assertEquals(StatusPagamento.AGUARDANDO_MP,pedido.getStatusPagamento());
        verify(repo).findByIdForUpdate(8L);
    }
    @Test void cancelamentoTardioExigeReembolso() throws Exception {
        pedido.setStatus(PedidoStatus.CANCELADO);
        confirmar("approved","42.90","CHAMA-MP-7");
        assertEquals(StatusPagamento.REEMBOLSO_PENDENTE,pedido.getStatusPagamento());
    }
    @Test void urlNaoPodeApontarParaDominioFalso() {
        assertTrue(MercadoPagoService.urlDoMercadoPago("https://www.mercadopago.com.br/checkout"));
        assertFalse(MercadoPagoService.urlDoMercadoPago("https://mercadopago.com.br.evil.example/"));
        assertFalse(MercadoPagoService.urlDoMercadoPago("http://www.mercadopago.com.br/"));
    }
}
