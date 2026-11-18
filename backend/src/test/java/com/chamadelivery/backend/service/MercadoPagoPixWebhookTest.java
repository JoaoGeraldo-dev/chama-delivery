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

class MercadoPagoPixWebhookTest {
    private MercadoPagoApi api;
    private PedidoRepository repo;
    private MercadoPagoService svc;
    private Pedido pedido;
    private final JsonMapper mapper = new JsonMapper();
    private static final String ORDER = "ORDTST01ABCDEFGHIJKLMNOPQ123";

    @BeforeEach void preparar() {
        api = mock(MercadoPagoApi.class);
        repo = mock(PedidoRepository.class);
        when(api.sandbox()).thenReturn(true);
        when(api.collectorId()).thenReturn("");
        svc = new MercadoPagoService(api, mock(PedidoService.class), repo, mock(UsuarioRepository.class), true);
        pedido = new Pedido();
        pedido.setId(7L);
        pedido.setTotal(new BigDecimal("50.00"));
        pedido.setFormaPagamento(FormaPagamento.MERCADO_PAGO_PIX);
        pedido.setStatus(PedidoStatus.PENDENTE);
        pedido.setStatusPagamento(StatusPagamento.AGUARDANDO_MP);
        pedido.setMpPreferenciaId(ORDER);
        pedido.setMpCheckoutUrl("https://www.mercadopago.com.br/sandbox/payments/123/ticket");
        when(repo.findByIdForUpdate(7L)).thenReturn(Optional.of(pedido));
    }

    private String resposta(String status, String detalhe, String metodo, String pago) {
        return """
            {"id":"%s","type":"online","processing_mode":"automatic",
             "external_reference":"CHAMA-MP-7","total_amount":"50.00","total_paid_amount":"%s",
             "status":"%s","status_detail":"%s",
             "transactions":{"payments":[{"id":"PAYPIX01ABCDEFGHIJKLMNOPQ123",
             "status":"%s","status_detail":"%s",
             "payment_method":{"id":"%s","type":"bank_transfer"}}]}}
            """.formatted(ORDER,pago,status,detalhe,status,detalhe,metodo);
    }

    @Test void aguardandoPixNaoMarcaPago() throws Exception {
        svc.aplicarOrderVerificada(mapper.readTree(resposta("action_required","waiting_transfer","pix","0.00")), ORDER);
        assertEquals(StatusPagamento.AGUARDANDO_MP, pedido.getStatusPagamento());
        assertNull(pedido.getPagamentoEm());
    }
    @Test void orderPixAcreditadaPodeConfirmar() throws Exception {
        svc.aplicarOrderVerificada(mapper.readTree(resposta("processed","accredited","pix","50.00")), ORDER);
        assertEquals(StatusPagamento.PAGO, pedido.getStatusPagamento());
        assertNotNull(pedido.getPagamentoEm());
    }
    @Test void naoAceitaOutroMeioDePagamento() throws Exception {
        svc.aplicarOrderVerificada(mapper.readTree(resposta("processed","accredited","visa","50.00")), ORDER);
        assertEquals(StatusPagamento.AGUARDANDO_MP, pedido.getStatusPagamento());
    }
    @Test void naoAceitaPagamentoParcialOuReferenciaTrocada() throws Exception {
        svc.aplicarOrderVerificada(mapper.readTree(resposta("processed", "accredited", "pix", "12.00")), ORDER);
        assertEquals(StatusPagamento.AGUARDANDO_MP, pedido.getStatusPagamento());
        assertNull(pedido.getPagamentoEm());

        // A referencia aponta para o pedido #999, que nao existe no repositorio simulado.
        // O servico responde 503 para que o provedor possa tentar novamente caso o
        // webhook tenha chegado antes de a transacao do pedido ser concluida.
        String referenciaInexistente = resposta("processed", "accredited", "pix", "50.00")
                .replace("CHAMA-MP-7", "CHAMA-MP-999");
        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> svc.aplicarOrderVerificada(mapper.readTree(referenciaInexistente), ORDER));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, erro.getStatusCode());
        assertEquals(StatusPagamento.AGUARDANDO_MP, pedido.getStatusPagamento());
        assertNull(pedido.getPagamentoEm());
    }

    @Test void referenciaDeOutroPedidoExistenteNaoConfirmaPagamento() throws Exception {
        // Mesmo existindo um pedido #999, a order recebida nao pertence a ele:
        // seu mpPreferenciaId e diferente de ORDER. Nenhum pedido pode virar PAGO.
        Pedido outro = new Pedido();
        outro.setId(999L);
        outro.setTotal(new BigDecimal("50.00"));
        outro.setFormaPagamento(FormaPagamento.MERCADO_PAGO_PIX);
        outro.setStatus(PedidoStatus.PENDENTE);
        outro.setStatusPagamento(StatusPagamento.AGUARDANDO_MP);
        outro.setMpPreferenciaId("ORDTST01OUTRAORDER123456789");
        outro.setMpCheckoutUrl("https://www.mercadopago.com.br/sandbox/payments/999/ticket");
        when(repo.findByIdForUpdate(999L)).thenReturn(Optional.of(outro));

        String referenciaDeOutroPedido = resposta("processed", "accredited", "pix", "50.00")
                .replace("CHAMA-MP-7", "CHAMA-MP-999");
        svc.aplicarOrderVerificada(mapper.readTree(referenciaDeOutroPedido), ORDER);

        assertEquals(StatusPagamento.AGUARDANDO_MP, pedido.getStatusPagamento());
        assertEquals(StatusPagamento.AGUARDANDO_MP, outro.getStatusPagamento());
        assertNull(pedido.getPagamentoEm());
        assertNull(outro.getPagamentoEm());
    }
}
