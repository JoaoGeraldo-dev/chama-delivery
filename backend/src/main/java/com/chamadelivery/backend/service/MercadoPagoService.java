package com.chamadelivery.backend.service;

import com.chamadelivery.backend.dto.CheckoutPagamentoDTO;
import com.chamadelivery.backend.dto.PedidoResponseDTO;
import com.chamadelivery.backend.model.*;
import com.chamadelivery.backend.repository.*;
import tools.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class MercadoPagoService {
    private final MercadoPagoApi api;
    private final PedidoService pedidosService;
    private final PedidoRepository pedidos;
    private final UsuarioRepository usuarios;
    private final boolean checkoutEnabled;

    public MercadoPagoService(MercadoPagoApi api, PedidoService pedidosService, PedidoRepository pedidos,
                             UsuarioRepository usuarios,
                             @Value("${chama.checkout.enabled:true}") boolean checkoutEnabled) {
        this.api=api;this.pedidosService=pedidosService;this.pedidos=pedidos;this.usuarios=usuarios;
        this.checkoutEnabled=checkoutEnabled;
    }
    public boolean disponivel() {return checkoutEnabled && api.configurado();}
    static boolean urlDoMercadoPago(String url) {
        try {
            java.net.URI uri=java.net.URI.create(url);
            String host=uri.getHost();
            return "https".equalsIgnoreCase(uri.getScheme()) && host!=null &&
                (host.equals("mercadopago.com") || host.endsWith(".mercadopago.com") ||
                 host.equals("mercadopago.com.br") || host.endsWith(".mercadopago.com.br"));
        } catch(Exception e) {return false;}
    }

    /** Locks + UUID existente evitam reenvios que descontam estoque duas vezes.
        Rede dentro da transação: se a API falhar, pedido e reserva são revertidos. */
    @Transactional
    public Map<String,Object> checkout(String email, CheckoutPagamentoDTO body) {
        if (!disponivel()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Checkout Mercado Pago ainda não disponível");
        if (body==null || body.enderecoId()==null || body.itens()==null || body.itens().isEmpty() ||
            body.formaPagamento()!=FormaPagamento.MERCADO_PAGO || body.trocoPara()!=null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Dados de checkout inválidos");
        String token;
        try {token=UUID.fromString(body.checkoutToken()).toString();}
        catch(Exception ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Identificador do checkout inválido");}
        Usuario comprador=usuarios.findByEmailForUpdate(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Usuário inválido"));
        Pedido pedido=pedidos.findByUsuarioIdAndCheckoutToken(comprador.getId(),token).orElse(null);
        if (pedido==null) {
            // Usa cálculo de frete, idade, locks de estoque e histórico já existentes.
            // PedidoService proíbe MERCADO_PAGO em /checkout normal, por isso cria primeiro
            // uma ordem sem cobrança e substitui seu método ANTES do commit.
            var dto=new com.chamadelivery.backend.dto.CheckoutRequestDTO();
            dto.setEnderecoId(body.enderecoId()); dto.setItens(body.itens());
            PedidoResponseDTO novo=pedidosService.checkoutTeste(email,dto);
            pedido=pedidos.findByIdForUpdate(novo.getId()).orElseThrow();
            pedido.setCheckoutToken(token);
            pedido.setFormaPagamento(FormaPagamento.MERCADO_PAGO);
            pedido.setStatusPagamento(StatusPagamento.AGUARDANDO_MP);
            pedidos.saveAndFlush(pedido);
        }
        if (pedido.getFormaPagamento()!=FormaPagamento.MERCADO_PAGO || pedido.getStatus()==PedidoStatus.CANCELADO ||
            pedido.getStatusPagamento()!=StatusPagamento.AGUARDANDO_MP)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Pedido incompatível, cancelado ou já pago");
        if (pedido.getMpCheckoutUrl()==null) {
            String url=api.urlPublica();
            Map<String,Object> preference=new LinkedHashMap<>();
            preference.put("items",List.of(Map.of("title","Pedido Chama Delivery #"+pedido.getId()+" (itens e entrega)",
                    "quantity",1,"unit_price",pedido.getTotal(),"currency_id","BRL")));
            preference.put("external_reference","CHAMA-MP-"+pedido.getId());
            preference.put("payer",Map.of("email",comprador.getEmail()));
            preference.put("back_urls",Map.of(
                    "success",url+"/?mp_return=success&pedido="+pedido.getId(),
                    "failure",url+"/?mp_return=failure&pedido="+pedido.getId(),
                    "pending",url+"/?mp_return=pending&pedido="+pedido.getId()));
            preference.put("auto_return","approved");
            preference.put("notification_url",url+"/webhooks/mercadopago");
            // Impedir boleto/offline: somente formas digitais aprovadas pelo Mercado Pago.
            preference.put("payment_methods",Map.of("excluded_payment_types",List.of(Map.of("id","ticket"))));
            preference.put("metadata",Map.of("chama_pedido_id",pedido.getId()));
            JsonNode result=api.criarPreferencia(preference,"chama-preferencia-"+pedido.getId());
            String checkout=result.path(api.sandbox()?"sandbox_init_point":"init_point").asText();
            // Em sandbox, NUNCA fazer fallback silencioso para checkout potencialmente produtivo.
            if (!urlDoMercadoPago(checkout))
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Mercado Pago não retornou checkout válido");
            String preferenceId=result.path("id").asText();
            if (preferenceId.isBlank())
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Preferência sem identificador");
            pedido.setMpPreferenciaId(preferenceId);
            pedido.setMpCheckoutUrl(checkout);
            pedidos.saveAndFlush(pedido);
        }
        return Map.of("pedidoId",pedido.getId(),"checkoutUrl",pedido.getMpCheckoutUrl(),"status","AGUARDANDO_MP");
    }

    @Transactional(readOnly=true)
    public Map<String,Object> retomar(Long pedidoId, String email) {
        // Pausar novos pagamentos também deve impedir retomadas de links antigos.
        // A consulta de status permanece permitida para quem já pagou.
        if (!checkoutEnabled)
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Pagamentos temporariamente pausados");
        Pedido p=pedidos.findById(pedidoId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND,"Pedido não encontrado"));
        if (!p.getUsuario().getEmail().equals(email) ||
            p.getFormaPagamento()!=FormaPagamento.MERCADO_PAGO)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Pedido não encontrado");
        if (p.getStatus()==PedidoStatus.CANCELADO || p.getStatusPagamento()!=StatusPagamento.AGUARDANDO_MP ||
            p.getMpCheckoutUrl()==null || !api.configurado())
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Este pagamento não pode ser retomado");
        return Map.of("pedidoId",pedidoId,"checkoutUrl",p.getMpCheckoutUrl());
    }

    // Conciliação manual para testes e webhooks perdidos. Somente dono do pedido ou ADMIN.
    @Transactional
    public Map<String,String> consultar(Long pedidoId,String email,boolean admin) {
        Pedido p=pedidos.findByIdForUpdate(pedidoId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND,"Pedido não encontrado"));
        if (!admin && !p.getUsuario().getEmail().equals(email))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Pedido não encontrado");
        if (p.getFormaPagamento()!=FormaPagamento.MERCADO_PAGO || p.getMpPreferenciaId()==null)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Pedido sem cobrança Mercado Pago");
        JsonNode encontrados=api.pesquisarPorPedido(pedidoId).path("results");
        if (encontrados.isArray()) for(JsonNode pagamento:encontrados) {
            String id=pagamento.path("id").asText();
            if (id.matches("[0-9]{1,30}"))
                aplicarPagamentoVerificado(api.consultarPagamento(id),id);
        }
        return Map.of("status",p.getStatusPagamento().name());
    }

    /** Nunca confiar no redirect ou no status informado no POST do webhook. */
    @Transactional
    public void receberWebhook(String xSignature,String requestId,String paymentId) {
        if (!api.configurado()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"MP indisponível");
        MercadoPagoWebhookValidator.validar(xSignature,requestId,paymentId,api.webhookSecret());
        JsonNode pagamento=api.consultarPagamento(paymentId); // origem do estado: API autenticada
        aplicarPagamentoVerificado(pagamento,paymentId);
    }

    public void aplicarPagamentoVerificado(JsonNode pagamento, String id) {
        String referencia=pagamento.path("external_reference").asText();
        if (!referencia.matches("CHAMA-MP-[0-9]{1,18}")) return;
        Long pedidoId;
        try {pedidoId=Long.valueOf(referencia.substring("CHAMA-MP-".length()));}
        catch(Exception e){return;}
        Pedido pedido=pedidos.findByIdForUpdate(pedidoId).orElse(null);
        if (pedido==null || pedido.getMpPreferenciaId()==null || pedido.getMpCheckoutUrl()==null)
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Pedido ainda não disponível para conciliação");
        if (pedido.getFormaPagamento()!=FormaPagamento.MERCADO_PAGO) return;
        String recebida=pagamento.path("id").asText();
        if (!recebida.equals(id) || !"BRL".equals(pagamento.path("currency_id").asText())) return;
        if (!api.collectorId().isBlank() && !api.collectorId().equals(pagamento.path("collector_id").asText())) return;
        if (!api.sandbox() && !pagamento.path("live_mode").asBoolean(false)) return;
        BigDecimal valor;
        try {valor=new BigDecimal(pagamento.path("transaction_amount").asText());}
        catch(Exception e){return;}
        if (valor.compareTo(pedido.getTotal())!=0) return; // parcial não equivale a pedido pago
        String status=pagamento.path("status").asText();
        if (status.equals("approved")) {
            if (pedido.getMpPagamentoId()!=null && !pedido.getMpPagamentoId().equals(id)) {
                pedido.setStatusPagamento(StatusPagamento.REEMBOLSO_PENDENTE); // possível cobrança duplicada
                return;
            }
            pedido.setMpPagamentoId(id);
            if (pedido.getStatus()==PedidoStatus.CANCELADO) {
                pedido.setStatusPagamento(StatusPagamento.REEMBOLSO_PENDENTE);
                return;
            }
            if (pedido.getStatusPagamento()!=StatusPagamento.PAGO) {
                pedido.setStatusPagamento(StatusPagamento.PAGO);
                pedido.setPagamentoEm(LocalDateTime.now());
            }
        } else if (status.equals("refunded") || status.equals("charged_back")) {
            if (id.equals(pedido.getMpPagamentoId()))
                pedido.setStatusPagamento(StatusPagamento.CANCELADO);
        }
        // Estados pending, rejected ou cancelled de UMA tentativa não cancelam todo o pedido.
    }

    /** Admin: reembolso TOTAL explícito, com idempotência por pedido. */
    @Transactional
    public Map<String,String> reembolsar(Long pedidoId) {
        Pedido pedido=pedidos.findByIdForUpdate(pedidoId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND,"Pedido não encontrado"));
        if (pedido.getFormaPagamento()!=FormaPagamento.MERCADO_PAGO ||
            pedido.getMpPagamentoId()==null || pedido.getStatusPagamento()!=StatusPagamento.REEMBOLSO_PENDENTE ||
            pedido.getStatus()!=PedidoStatus.CANCELADO)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cancele o pedido pago primeiro; reembolso só para Mercado Pago");
        JsonNode resultado=api.reembolsar(pedido.getMpPagamentoId(),"chama-reembolso-"+pedidoId);
        String status=resultado.path("status").asText();
        if (!"approved".equals(status) && !"refunded".equals(status) && !"processed".equals(status))
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Reembolso pendente de confirmação no Mercado Pago");
        // Provedor confirmou o reembolso. Webhook posterior mantém idempotência.
        pedido.setStatusPagamento(StatusPagamento.CANCELADO);
        return Map.of("status","REEMBOLSADO");
    }
}
