package com.chamadelivery.backend.service;

import com.chamadelivery.backend.dto.CheckoutPagamentoDTO;
import com.chamadelivery.backend.dto.ItemPedidoRequestDTO;
import com.chamadelivery.backend.model.*;
import com.chamadelivery.backend.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MercadoPagoPixServiceTest {
    private static final String ORDER = "ORDTST01ABCDEFGHIJKLMNOPQ123";
    private MercadoPagoApi api;
    private PedidoRepository repo;
    private UsuarioRepository users;
    private PedidoService pedidoService;
    private MercadoPagoPixService pix;
    private Pedido pedido;
    private Usuario comprador;
    private final JsonMapper mapper = new JsonMapper();

    @BeforeEach void preparar() {
        api = mock(MercadoPagoApi.class);
        repo = mock(PedidoRepository.class);
        users = mock(UsuarioRepository.class);
        pedidoService = mock(PedidoService.class);
        when(api.configurado()).thenReturn(true);
        when(api.sandbox()).thenReturn(true);
        pix = new MercadoPagoPixService(api, pedidoService, repo, users, true, true, false);
        comprador = new Usuario();
        comprador.setId(18L);
        comprador.setEmail("cliente@teste.example");
        comprador.setRole(Role.CLIENTE);
        pedido = new Pedido();
        pedido.setId(7L);
        pedido.setUsuario(comprador);
        pedido.setFormaPagamento(FormaPagamento.MERCADO_PAGO_PIX);
        pedido.setStatus(PedidoStatus.PENDENTE);
        pedido.setStatusPagamento(StatusPagamento.AGUARDANDO_MP);
        pedido.setTotal(new BigDecimal("50.00"));
        when(users.findByEmailForUpdate(comprador.getEmail())).thenReturn(Optional.of(comprador));
        when(repo.findByUsuarioIdAndCheckoutToken(eq(18L), anyString())).thenReturn(Optional.of(pedido));
        when(repo.findById(7L)).thenReturn(Optional.of(pedido));
    }

    private JsonNode exemplo() throws Exception {
        return mapper.readTree("""
            {"id":"%s","external_reference":"CHAMA-MP-7","type":"online",
             "processing_mode":"automatic","total_amount":"50.00","status":"action_required",
             "transactions":{"payments":[{"amount":"50.00","status":"action_required",
               "payment_method":{"id":"pix","type":"bank_transfer",
               "ticket_url":"https://www.mercadopago.com.br/sandbox/payments/123/ticket",
               "qr_code":"pix-exemplo","qr_code_base64":"aGVsbG8="}}]}}
            """.formatted(ORDER));
    }

    private CheckoutPagamentoDTO dados() {
        ItemPedidoRequestDTO item = new ItemPedidoRequestDTO();
        item.setProdutoId(1L);
        item.setQuantidade(1);
        return new CheckoutPagamentoDTO(1L, List.of(item), FormaPagamento.MERCADO_PAGO_PIX, null,
                UUID.randomUUID().toString());
    }

    @Test void formatoOficialOrdersApiPix() {
        Map<String,Object> corpo = MercadoPagoPixService.payload(7L, new BigDecimal("50"), "cliente@teste.example");
        assertEquals("automatic", corpo.get("processing_mode"));
        assertEquals("50.00", corpo.get("total_amount"));
        assertEquals("CHAMA-MP-7", corpo.get("external_reference"));
        Map<?,?> transacoes = (Map<?,?>) corpo.get("transactions");
        Map<?,?> pagamento = (Map<?,?>) ((List<?>)transacoes.get("payments")).get(0);
        assertEquals("50.00", pagamento.get("amount"));
        assertEquals(Map.of("id","pix","type","bank_transfer"), pagamento.get("payment_method"));
        assertFalse(corpo.containsKey("access_token"));
    }

    @Test void modoNormalNaoEnviaAPRO() {
        var normal = MercadoPagoPixService.payload(7L, new BigDecimal("50.00"),
                "cliente@teste.example");
        var pagador = (Map<?, ?>) normal.get("payer");
        assertEquals("cliente@teste.example", pagador.get("email"));
        assertFalse(pagador.containsKey("first_name"));
    }

    @Test void modoAprovacaoDocumentadoIncluiAPROSomenteParaTeste() throws Exception {
        var emTeste = new MercadoPagoPixService(api, pedidoService, repo, users,
                true, true, true);
        when(api.criarOrder(anyMap(), anyString())).thenReturn(exemplo());
        emTeste.criar(comprador.getEmail(), dados());
        @SuppressWarnings("unchecked")
        org.mockito.ArgumentCaptor<Map<String, Object>> cap =
                org.mockito.ArgumentCaptor.forClass((Class) Map.class);
        verify(api).criarOrder(cap.capture(), eq(MercadoPagoPixService.idempotencia(7L)));
        var pagador = (Map<?, ?>) cap.getValue().get("payer");
        assertEquals("APRO", pagador.get("first_name"));
        assertEquals("cliente@teste.example", pagador.get("email"));
        assertEquals(StatusPagamento.AGUARDANDO_MP, pedido.getStatusPagamento());
        // A flag nunca credita o pagamento no banco. So a consulta autenticada pode fazer isso.
    }

    @Test void naoHabilitaPixOuSimulacaoSemSandbox() {
        var emTeste = new MercadoPagoPixService(api, pedidoService, repo, users,
                true, true, true);
        when(api.sandbox()).thenReturn(false);
        assertFalse(emTeste.disponivel());
        assertThrows(ResponseStatusException.class,
                () -> emTeste.criar(comprador.getEmail(), dados()));
        verify(api, never()).criarOrder(anyMap(), anyString());
    }

    @Test void criaUmaUnicaOrderERetornaQrDeTeste() throws Exception {
        when(api.criarOrder(anyMap(), anyString())).thenReturn(exemplo());
        var resposta = pix.criar(comprador.getEmail(), dados());
        assertEquals(7L, resposta.get("pedidoId"));
        assertEquals("TESTE", resposta.get("ambiente"));
        assertEquals("pix-exemplo", resposta.get("codigoCopiaCola"));
        assertEquals(ORDER, pedido.getMpPreferenciaId());
        assertEquals(StatusPagamento.AGUARDANDO_MP, pedido.getStatusPagamento());
        verify(api, times(1)).criarOrder(anyMap(), anyString());
        assertEquals(MercadoPagoPixService.idempotencia(7L), MercadoPagoPixService.idempotencia(7L));
    }

    @Test void retryNaoCriaNovaCobranca() throws Exception {
        pedido.setMpPreferenciaId(ORDER);
        pedido.setMpCheckoutUrl("https://www.mercadopago.com.br/sandbox/payments/123/ticket");
        when(api.consultarOrder(ORDER)).thenReturn(exemplo());
        assertEquals(ORDER, pix.criar(comprador.getEmail(), dados()).get("orderId"));
        verify(api, never()).criarOrder(anyMap(), anyString());
    }

    @Test void impedePedidoDeOutroCliente() {
        pedido.setMpPreferenciaId(ORDER);
        assertThrows(ResponseStatusException.class, () -> pix.recuperar(7L, "intruso@teste.example"));
        verify(api, never()).consultarOrder(anyString());
    }

    @Test void naoAceitaLinkExternoOuValorDivergente() throws Exception {
        String original = mapper.writeValueAsString(exemplo());
        assertThrows(ResponseStatusException.class, () -> MercadoPagoPixService.extrair(
                mapper.readTree(original.replace("https://www.mercadopago.com.br", "https://evil.example")),
                7L, new BigDecimal("50.00")));
        assertThrows(ResponseStatusException.class, () -> MercadoPagoPixService.extrair(
                exemplo(), 7L, new BigDecimal("100.00")));
        assertThrows(ResponseStatusException.class, () -> MercadoPagoPixService.extrair(
                mapper.readTree(original.replace("\"id\":\"pix\"", "\"id\":\"visa\"")),
                7L, new BigDecimal("50.00")));
    }

    @Test void pixDesligadoPorPadraoOuEmProducao() {
        assertFalse(new MercadoPagoPixService(api, pedidoService, repo, users, true, false, true).disponivel());
        when(api.sandbox()).thenReturn(false);
        assertFalse(pix.disponivel());
        assertThrows(ResponseStatusException.class, () -> pix.criar(comprador.getEmail(), dados()));
    }
}
