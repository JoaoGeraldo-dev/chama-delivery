package com.chamadelivery.backend.service;

import com.chamadelivery.backend.dto.CheckoutPagamentoDTO;
import com.chamadelivery.backend.dto.PedidoResponseDTO;
import com.chamadelivery.backend.dto.CheckoutRequestDTO;
import com.chamadelivery.backend.model.*;
import com.chamadelivery.backend.repository.PedidoRepository;
import com.chamadelivery.backend.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Pix pelo Mercado Pago Orders API. Diferente do Pix legado Asaas.
 * Apenas TESTE e mediante flag explicita enquanto esta integracao estiver em homologacao.
 * QR Code jamais confirma pagamento: o status PAGO vem exclusivamente do GET autenticado da
 * order, apos webhook HMAC valido ou conciliacao autenticada.
 */
@Service
public class MercadoPagoPixService {
    private final MercadoPagoApi api;
    private final PedidoService pedidoService;
    private final PedidoRepository pedidos;
    private final UsuarioRepository usuarios;
    private final boolean checkoutHabilitado;
    private final boolean pixHabilitado;
    // APRO: somente homologacao do Pix na API do Mercado Pago. Nunca alterar status local diretamente.
    private final boolean pixTesteAprovacaoAutomatica;

    public MercadoPagoPixService(MercadoPagoApi api, PedidoService pedidoService,
                                PedidoRepository pedidos, UsuarioRepository usuarios,
                                @Value("${chama.checkout.enabled:false}") boolean checkoutHabilitado,
                                @Value("${chama.mp.pix-habilitado:false}") boolean pixHabilitado,
                                @Value("${MP_PIX_TESTE_APROVACAO_AUTOMATICA:false}") boolean pixTesteAprovacaoAutomatica) {
        this.api = api;
        this.pedidoService = pedidoService;
        this.pedidos = pedidos;
        this.usuarios = usuarios;
        this.checkoutHabilitado = checkoutHabilitado;
        this.pixHabilitado = pixHabilitado;
        this.pixTesteAprovacaoAutomatica = pixTesteAprovacaoAutomatica;
    }

    public boolean disponivel() {
        return pixHabilitado && checkoutHabilitado && api.configurado() && api.sandbox();
    }

    private void exigirHabilitado() {
        if (!disponivel())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Pix Mercado Pago disponível somente em homologação local habilitada");
    }

    static String idempotencia(Long id) {
        return UUID.nameUUIDFromBytes(("chama:mp-pix:" + id)
                .getBytes(StandardCharsets.UTF_8)).toString();
    }

    static Map<String, Object> payload(Long id, BigDecimal total, String email) {
        return payload(id, total, email, false);
    }

    /**
     * O nome APRO eh um dado de teste DOCUMENTADO pelo Mercado Pago para Pix via Orders API.
     * Esta alteracao so deve ser usada com credenciais de teste. Nao simula pagamento local.
     */
    static Map<String, Object> payload(Long id, BigDecimal total, String email,
                                       boolean aprovarAutomaticamenteEmTeste) {
        String valor = total.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
        Map<String, Object> payment = new LinkedHashMap<>();
        payment.put("amount", valor);
        payment.put("payment_method", Map.of("id", "pix", "type", "bank_transfer"));
        Map<String, Object> order = new LinkedHashMap<>();
        order.put("type", "online");
        order.put("processing_mode", "automatic");
        order.put("total_amount", valor);
        order.put("external_reference", "CHAMA-MP-" + id);
        Map<String, Object> pagador = new LinkedHashMap<>();
        pagador.put("email", email);
        if (aprovarAutomaticamenteEmTeste) pagador.put("first_name", "APRO");
        order.put("payer", pagador);
        order.put("transactions", Map.of("payments", List.of(payment)));
        return order;
    }

    /** Uma cobranca por token, estoque e frete calculados no servidor. */
    @Transactional
    public Map<String, Object> criar(String email, CheckoutPagamentoDTO body) {
        exigirHabilitado();
        if (body == null || body.enderecoId() == null || body.itens() == null || body.itens().isEmpty()
                || body.formaPagamento() != FormaPagamento.MERCADO_PAGO_PIX || body.trocoPara() != null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Checkout Pix inválido");
        String token;
        try { token = UUID.fromString(body.checkoutToken()).toString(); }
        catch (Exception e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Token do checkout inválido"); }
        Usuario comprador = usuarios.findByEmailForUpdate(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuário não encontrado"));
        if (comprador.getRole() != Role.CLIENTE)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Apenas clientes podem comprar");
        Pedido pedido = pedidos.findByUsuarioIdAndCheckoutToken(comprador.getId(), token).orElse(null);
        if (pedido == null) {
            CheckoutRequestDTO dto = new CheckoutRequestDTO();
            dto.setEnderecoId(body.enderecoId());
            dto.setItens(body.itens());
            PedidoResponseDTO criado = pedidoService.checkoutTeste(email, dto);
            pedido = pedidos.findByIdForUpdate(criado.getId()).orElseThrow();
            pedido.setCheckoutToken(token);
            pedido.setFormaPagamento(FormaPagamento.MERCADO_PAGO_PIX);
            pedido.setStatusPagamento(StatusPagamento.AGUARDANDO_MP);
            pedidos.saveAndFlush(pedido);
        }
        if (pedido.getFormaPagamento() != FormaPagamento.MERCADO_PAGO_PIX ||
                pedido.getStatus() == PedidoStatus.CANCELADO ||
                pedido.getStatusPagamento() != StatusPagamento.AGUARDANDO_MP)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Pix não pode ser retomado");

        if (pedido.getMpPreferenciaId() == null) {
            JsonNode order = api.criarOrder(payload(pedido.getId(), pedido.getTotal(), comprador.getEmail(),
                            pixTesteAprovacaoAutomatica && api.sandbox()),
                    idempotencia(pedido.getId()));
            PixOrderResposta pix = extrair(order, pedido.getId(), pedido.getTotal());
            pedido.setMpPreferenciaId(pix.orderId());
            pedido.setMpCheckoutUrl(pix.ticketUrl());
            pedidos.saveAndFlush(pedido);
            return pix.map(pedido.getId());
        }
        // Retry do mesmo checkout nao cria segunda cobranca.
        return buscarPixDoPedido(pedido);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> recuperar(Long id, String email) {
        exigirHabilitado();
        Pedido pedido = pedidos.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado"));
        if (!pedido.getUsuario().getEmail().equals(email))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado");
        if (pedido.getFormaPagamento() != FormaPagamento.MERCADO_PAGO_PIX ||
                pedido.getStatus() == PedidoStatus.CANCELADO ||
                pedido.getStatusPagamento() != StatusPagamento.AGUARDANDO_MP)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Pix não está pendente");
        return buscarPixDoPedido(pedido);
    }

    private Map<String, Object> buscarPixDoPedido(Pedido pedido) {
        if (!MercadoPagoService.orderNova(pedido.getMpPreferenciaId()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Pix ainda não gerado");
        JsonNode order = api.consultarOrder(pedido.getMpPreferenciaId());
        PixOrderResposta pix = extrair(order, pedido.getId(), pedido.getTotal());
        if (!pedido.getMpPreferenciaId().equals(pix.orderId()))
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Order Pix divergente");
        return pix.map(pedido.getId());
    }

    /** Sem confiar em dados do frontend: IDs, referencia, valor e forma de pagamento verificados. */
    static PixOrderResposta extrair(JsonNode order, Long id, BigDecimal total) {
        String orderId = order.path("id").asText("");
        if (!MercadoPagoService.orderNova(orderId) ||
                !("CHAMA-MP-" + id).equals(order.path("external_reference").asText()) ||
                !"online".equals(order.path("type").asText()) ||
                !"automatic".equals(order.path("processing_mode").asText()))
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Order Pix inconsistente");
        String moeda = order.path("currency").asText("");
        if (!moeda.isBlank() && !"BRL".equals(moeda))
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Moeda da order Pix inválida");
        try {
            if (new BigDecimal(order.path("total_amount").asText()).compareTo(total) != 0)
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Valor da order Pix divergente");
        } catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Valor Pix inválido");
        }
        JsonNode payments = order.path("transactions").path("payments");
        if (!payments.isArray() || payments.size() != 1)
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Transação Pix ausente");
        JsonNode payment = payments.get(0);
        JsonNode method = payment.path("payment_method");
        if (!"pix".equals(method.path("id").asText()) ||
                !"bank_transfer".equals(method.path("type").asText()))
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Meio de pagamento não é Pix");
        String ticket = method.path("ticket_url").asText("");
        if (!MercadoPagoService.urlDoMercadoPago(ticket) || ticket.length() > 800)
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Link Pix inseguro ou indisponível");
        String copia = method.path("qr_code").asText("");
        String qr = method.path("qr_code_base64").asText("");
        if (copia.length() > 4096 || qr.length() > 200000 ||
                (!qr.isEmpty() && !qr.matches("[A-Za-z0-9+/=]+")))
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "QR Code Pix inválido");
        return new PixOrderResposta(orderId, ticket, copia, qr);
    }

    record PixOrderResposta(String orderId, String ticketUrl, String copiaCola, String imagemBase64) {
        Map<String, Object> map(Long id) {
            return Map.of("pedidoId", id, "orderId", orderId,
                    "ticketUrl", ticketUrl, "codigoCopiaCola", copiaCola,
                    "qrCodeBase64", imagemBase64, "ambiente", "TESTE",
                    "status", "AGUARDANDO_MP");
        }
    }
}
