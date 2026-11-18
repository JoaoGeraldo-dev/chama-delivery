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
    private NotificacoesService notificacoes;
    @org.springframework.beans.factory.annotation.Autowired
    public void setNotificacoes(NotificacoesService notificacoes) { this.notificacoes = notificacoes; }
    private void avisar(Pedido p, TipoNotificacao tipo) {
        if (notificacoes != null) notificacoes.registrar(p, tipo);
    }

    public MercadoPagoService(MercadoPagoApi api, PedidoService pedidosService, PedidoRepository pedidos,
                             UsuarioRepository usuarios,
                             @Value("${chama.checkout.enabled:true}") boolean checkoutEnabled) {
        this.api=api;this.pedidosService=pedidosService;this.pedidos=pedidos;this.usuarios=usuarios;
        this.checkoutEnabled=checkoutEnabled;
    }
    public boolean disponivel() {return checkoutEnabled && api.configurado();}
    public boolean emTeste() {return api.sandbox();}
    private static String chaveIdempotente(String operacao, Long pedidoId) {
        return UUID.nameUUIDFromBytes(("chama:" + operacao + ":" + pedidoId)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
    }
    static boolean orderNova(String id) {
        return id != null && id.matches("ORD[A-Za-z0-9_-]{1,97}");
    }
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
        if (pedido.getMpCheckoutUrl() == null) {
            // Uma order por checkoutToken; a chave UUID evita cobranças duplicadas no retry.
            String url = api.urlPublica();
            String total = pedido.getTotal().setScale(2, java.math.RoundingMode.UNNECESSARY).toPlainString();
            Map<String,Object> order = new LinkedHashMap<>();
            order.put("type", "online");
            order.put("processing_mode", "manual");
            order.put("total_amount", total);
            order.put("external_reference", "CHAMA-MP-" + pedido.getId());
            order.put("payer", Map.of("email", comprador.getEmail()));
            order.put("items", List.of(Map.of(
                    "title", "Pedido Chama Delivery #" + pedido.getId() + " (itens e entrega)",
                    "quantity", 1, "unit_price", total)));
            order.put("config", Map.of("online", Map.of(
                    "success_url", url + "/?mp_return=success&pedido=" + pedido.getId(),
                    "failure_url", url + "/?mp_return=failure&pedido=" + pedido.getId(),
                    "pending_url", url + "/?mp_return=pending&pedido=" + pedido.getId(),
                    "auto_return", "approved")));

            JsonNode resposta = api.criarOrder(order, token);
            String checkout = resposta.path("checkout_url").asText("");
            String orderId = resposta.path("id").asText("");
            if (!urlDoMercadoPago(checkout) || !orderNova(orderId))
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Mercado Pago não retornou uma order válida");
            // O nome da coluna legado é mantido para não alterar tabelas já existentes no Aiven.
            pedido.setMpPreferenciaId(orderId);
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
    public Map<String,String> consultar(Long pedidoId, String email, boolean admin) {
        Pedido p = pedidos.findByIdForUpdate(pedidoId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado"));
        if (!admin && !p.getUsuario().getEmail().equals(email))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado");
        if ((p.getFormaPagamento() != FormaPagamento.MERCADO_PAGO &&
             p.getFormaPagamento() != FormaPagamento.MERCADO_PAGO_PIX) || p.getMpPreferenciaId() == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Pedido sem cobrança Mercado Pago");

        if (orderNova(p.getMpPreferenciaId())) {
            String id = p.getMpPreferenciaId();
            aplicarOrderVerificada(api.consultarOrder(id), id);
        } else {
            // Somente pedidos antigos baseados em Preferences/Payments.
            JsonNode encontrados = api.pesquisarPorPedido(pedidoId).path("results");
            if (encontrados.isArray()) for (JsonNode pagamento : encontrados) {
                String id = pagamento.path("id").asText();
                if (id.matches("[0-9]{1,30}"))
                    aplicarPagamentoVerificado(api.consultarPagamento(id), id);
            }
        }
        return Map.of("status", p.getStatusPagamento().name());
    }

    /** Conciliação interna periódica; não expõe um endpoint anônimo de consulta. */
    @Transactional
    public void conciliarPedidoPendente(Long pedidoId) {
        Pedido pedido = pedidos.findByIdForUpdate(pedidoId).orElse(null);
        if (pedido == null || (pedido.getFormaPagamento() != FormaPagamento.MERCADO_PAGO &&
                pedido.getFormaPagamento() != FormaPagamento.MERCADO_PAGO_PIX) ||
                pedido.getMpPreferenciaId() == null ||
                (pedido.getStatusPagamento() != StatusPagamento.AGUARDANDO_MP &&
                 pedido.getStatusPagamento() != StatusPagamento.REEMBOLSO_PENDENTE)) return;
        if (orderNova(pedido.getMpPreferenciaId())) {
            String id = pedido.getMpPreferenciaId();
            aplicarOrderVerificada(api.consultarOrder(id), id);
        }
    }

    /** A origem do estado é SEMPRE GET autenticado; nunca o corpo/redirect do webhook. */
    @Transactional
    public void receberWebhook(String tipo, String assinatura, String requestId, String dataId) {
        if (!api.configurado())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "MP indisponível");
        MercadoPagoWebhookValidator.validar(assinatura, requestId, dataId, api.webhookSecret());
        if ("order".equals(tipo)) {
            aplicarOrderVerificada(api.consultarOrder(dataId), dataId);
        } else if ("payment".equals(tipo) && dataId.matches("[0-9]{1,30}")) {
            // Compatibilidade: eventos antigos já enviados pela API de Preferences.
            aplicarPagamentoVerificado(api.consultarPagamento(dataId), dataId);
        }
    }

    /**
     * Conciliação de Orders: ID, referência, vendedor, moeda, valor e estado precisam bater.
     * Executado dentro de transação com lock no pedido para ser idempotente.
     */
    void aplicarOrderVerificada(JsonNode order, String id) {
        if (!orderNova(id) || !id.equals(order.path("id").asText())) return;
        String referencia = order.path("external_reference").asText();
        if (!referencia.matches("CHAMA-MP-[0-9]{1,18}")) return;
        Long pedidoId;
        try { pedidoId = Long.valueOf(referencia.substring("CHAMA-MP-".length())); }
        catch (Exception e) { return; }
        Pedido pedido = pedidos.findByIdForUpdate(pedidoId).orElse(null);
        if (pedido == null || pedido.getMpPreferenciaId() == null || pedido.getMpCheckoutUrl() == null)
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Pedido ainda não disponível para conciliação");
        if (pedido.getFormaPagamento() != FormaPagamento.MERCADO_PAGO &&
                pedido.getFormaPagamento() != FormaPagamento.MERCADO_PAGO_PIX) return;
        // NÃO aceitar uma order diferente, mesmo que indique o mesmo pedido na referência externa.
        if (!id.equals(pedido.getMpPreferenciaId())) return;
        if (!"online".equals(order.path("type").asText())) return;
        // A resposta oficial da Orders API para Pix pode omitir currency; se vier,
        // precisa ser BRL. Para cartão mantemos a checagem original estrita.
        String moeda = order.path("currency").asText("");
        if (pedido.getFormaPagamento() == FormaPagamento.MERCADO_PAGO_PIX) {
            if (!moeda.isEmpty() && !"BRL".equals(moeda)) return;
            if (!"automatic".equals(order.path("processing_mode").asText())) return;
            JsonNode pagamentosPix = order.path("transactions").path("payments");
            if (!pagamentosPix.isArray() || pagamentosPix.size() != 1 ||
                    !"pix".equals(pagamentosPix.get(0).path("payment_method").path("id").asText()) ||
                    !"bank_transfer".equals(pagamentosPix.get(0).path("payment_method").path("type").asText())) return;
        } else if (!"BRL".equals(moeda)) return;
        if (!api.collectorId().isBlank() && !api.collectorId().equals(order.path("user_id").asText())) return;
        if (!api.sandbox() && order.path("live_mode").isBoolean() && !order.path("live_mode").asBoolean(false)) return;

        BigDecimal valor;
        try { valor = new BigDecimal(order.path("total_amount").asText()); }
        catch (Exception e) { return; }
        if (valor.compareTo(pedido.getTotal()) != 0) return;

        String status = order.path("status").asText();
        String detalhe = order.path("status_detail").asText();
        // Terminal sem cobrança: devolver o estoque uma única vez pelo fluxo oficial
        // de cancelamento, somente quando a order verificada é a do próprio pedido.
        // Nunca reabrir pedidos cancelados nem reverter pagamentos confirmados.
        if (("canceled".equals(status) || "failed".equals(status)) &&
                pedido.getStatusPagamento() == StatusPagamento.AGUARDANDO_MP) {
            if (pedido.getStatus() != PedidoStatus.CANCELADO) {
                pedidosService.atualizarStatus(pedidoId, PedidoStatus.CANCELADO);
            }
            return;
        }
        // Contestações não são vendas integralmente quitadas; preservar o pedido
        // para auditoria, mas impedir avanço da entrega baseado em PAGO.
        if ("charged_back".equals(status)) {
            if (pedido.getStatusPagamento() == StatusPagamento.PAGO) {
                pedido.setStatusPagamento(StatusPagamento.REEMBOLSO_PENDENTE);
            }
            return;
        }
        if ("refunded".equals(status) && "refunded".equals(detalhe)) {
            // Reembolso total confirmado no provedor, ainda que a notificação se repita.
            if (pedido.getStatusPagamento() != StatusPagamento.CANCELADO) {
                pedido.setStatusPagamento(StatusPagamento.CANCELADO);
                avisar(pedido, TipoNotificacao.PAGAMENTO_ESTORNADO);
            }
            return;
        }
        if ("processed".equals(status) && "partially_refunded".equals(detalhe)) {
            // Não tratar reembolso parcial como venda integral quitada.
            pedido.setStatusPagamento(StatusPagamento.REEMBOLSO_PENDENTE);
            return;
        }
        if (!"processed".equals(status) || !"accredited".equals(detalhe)) return;

        BigDecimal recebido;
        try { recebido = new BigDecimal(order.path("total_paid_amount").asText()); }
        catch (Exception e) { return; }
        if (recebido.compareTo(pedido.getTotal()) != 0) return;

        String pagamentoId = "";
        JsonNode pagamentos = order.path("transactions").path("payments");
        if (pagamentos.isArray()) for (JsonNode pagamento : pagamentos) {
            if ("processed".equals(pagamento.path("status").asText()) &&
                    "accredited".equals(pagamento.path("status_detail").asText())) {
                pagamentoId = pagamento.path("id").asText("");
                break;
            }
        }
        if (pagamentoId.isBlank() || pagamentoId.length() > 100) return;
        if (pedido.getMpPagamentoId() != null && !pedido.getMpPagamentoId().equals(pagamentoId)) {
            pedido.setStatusPagamento(StatusPagamento.REEMBOLSO_PENDENTE);
            return;
        }
        pedido.setMpPagamentoId(pagamentoId);
        if (pedido.getStatus() == PedidoStatus.CANCELADO) {
            pedido.setStatusPagamento(StatusPagamento.REEMBOLSO_PENDENTE);
            return;
        }
        if (pedido.getStatusPagamento() != StatusPagamento.PAGO &&
                pedido.getStatusPagamento() != StatusPagamento.CANCELADO &&
                pedido.getStatusPagamento() != StatusPagamento.REEMBOLSO_PENDENTE) {
            pedido.setStatusPagamento(StatusPagamento.PAGO);
            pedido.setPagamentoEm(LocalDateTime.now());
            avisar(pedido, TipoNotificacao.PAGAMENTO_APROVADO);
        }
    }

    /** Legado: consulta de transações anteriores à migração de Preferences para Orders. */
    void aplicarPagamentoVerificado(JsonNode pagamento, String id) {
        String referencia = pagamento.path("external_reference").asText();
        if (!referencia.matches("CHAMA-MP-[0-9]{1,18}")) return;
        Long pedidoId;
        try { pedidoId = Long.valueOf(referencia.substring("CHAMA-MP-".length())); }
        catch (Exception e) { return; }
        Pedido pedido = pedidos.findByIdForUpdate(pedidoId).orElse(null);
        if (pedido == null || pedido.getMpPreferenciaId() == null || pedido.getMpCheckoutUrl() == null)
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Pedido ainda não disponível para conciliação");
        if (pedido.getFormaPagamento() != FormaPagamento.MERCADO_PAGO || orderNova(pedido.getMpPreferenciaId())) return;
        if (!id.equals(pagamento.path("id").asText()) || !"BRL".equals(pagamento.path("currency_id").asText())) return;
        if (!api.collectorId().isBlank() && !api.collectorId().equals(pagamento.path("collector_id").asText())) return;
        if (!api.sandbox() && !pagamento.path("live_mode").asBoolean(false)) return;
        BigDecimal valor;
        try { valor = new BigDecimal(pagamento.path("transaction_amount").asText()); }
        catch (Exception e) { return; }
        if (valor.compareTo(pedido.getTotal()) != 0) return;
        String status = pagamento.path("status").asText();
        if ("approved".equals(status)) {
            if (pedido.getMpPagamentoId() != null && !pedido.getMpPagamentoId().equals(id)) {
                pedido.setStatusPagamento(StatusPagamento.REEMBOLSO_PENDENTE);
                return;
            }
            pedido.setMpPagamentoId(id);
            if (pedido.getStatus() == PedidoStatus.CANCELADO) {
                pedido.setStatusPagamento(StatusPagamento.REEMBOLSO_PENDENTE);
                return;
            }
            if (pedido.getStatusPagamento() != StatusPagamento.PAGO &&
                    pedido.getStatusPagamento() != StatusPagamento.CANCELADO &&
                    pedido.getStatusPagamento() != StatusPagamento.REEMBOLSO_PENDENTE) {
                pedido.setStatusPagamento(StatusPagamento.PAGO);
                pedido.setPagamentoEm(LocalDateTime.now());
                avisar(pedido, TipoNotificacao.PAGAMENTO_APROVADO);
            }
        } else if (("refunded".equals(status) || "charged_back".equals(status)) &&
                id.equals(pedido.getMpPagamentoId())) {
            pedido.setStatusPagamento(StatusPagamento.CANCELADO);
        }
    }

    /**
     * Antes de o ADMIN cancelar um pedido ainda não pago, encerra também a cobrança
     * no provedor. Assim não devolvemos estoque deixando o checkout antigo pagável.
     * Pedidos já pagos seguem o fluxo existente de cancelamento + reembolso.
     */
    @Transactional
    public void prepararCancelamentoAdmin(Long pedidoId) {
        Pedido pedido = pedidos.findByIdForUpdate(pedidoId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado"));
        if ((pedido.getFormaPagamento() != FormaPagamento.MERCADO_PAGO &&
                pedido.getFormaPagamento() != FormaPagamento.MERCADO_PAGO_PIX) ||
                pedido.getStatus() == PedidoStatus.CANCELADO ||
                pedido.getStatusPagamento() == StatusPagamento.PAGO ||
                pedido.getStatusPagamento() == StatusPagamento.REEMBOLSO_PENDENTE ||
                pedido.getStatusPagamento() == StatusPagamento.CANCELADO) return;
        if (pedido.getStatusPagamento() != StatusPagamento.AGUARDANDO_MP) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Estado de pagamento inválido");
        }
        String id = pedido.getMpPreferenciaId();
        if (id == null) return; // Pedido sem cobrança remota.
        if (!orderNova(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Pedido do checkout antigo: cancele a cobrança diretamente no provedor antes de prosseguir");
        }
        JsonNode order = api.consultarOrder(id);
        if (!id.equals(order.path("id").asText()) ||
                !("CHAMA-MP-" + pedidoId).equals(order.path("external_reference").asText())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Order do Mercado Pago não corresponde ao pedido");
        }
        if (!"BRL".equals(order.path("currency").asText()) ||
                (api.collectorId() != null && !api.collectorId().isBlank() &&
                 !api.collectorId().equals(order.path("user_id").asText()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Moeda ou vendedor da cobrança não correspondem ao pedido");
        }
        try {
            if (new BigDecimal(order.path("total_amount").asText()).compareTo(pedido.getTotal()) != 0)
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Valor da cobrança não corresponde ao pedido");
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Valor inválido na cobrança remota");
        }
        String status = order.path("status").asText();
        if ("canceled".equals(status) || "failed".equals(status)) return;
        if (!"created".equals(status) && !"action_required".equals(status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Pagamento pode estar em processamento. Consulte a order antes de cancelar");
        }
        JsonNode resposta = api.cancelarOrder(id, chaveIdempotente("cancelamento", pedidoId));
        if (!id.equals(resposta.path("id").asText()) ||
                !"canceled".equals(resposta.path("status").asText())) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "O Mercado Pago ainda não confirmou o cancelamento da cobrança");
        }
    }

    /** Reembolso total apenas após cancelamento explícito por ADMIN. */
    @Transactional
    public Map<String,String> reembolsar(Long pedidoId) {
        Pedido pedido = pedidos.findByIdForUpdate(pedidoId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado"));
        if ((pedido.getFormaPagamento() != FormaPagamento.MERCADO_PAGO &&
             pedido.getFormaPagamento() != FormaPagamento.MERCADO_PAGO_PIX) ||
            pedido.getMpPreferenciaId() == null ||
            pedido.getStatusPagamento() != StatusPagamento.REEMBOLSO_PENDENTE ||
            pedido.getStatus() != PedidoStatus.CANCELADO)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cancele o pedido pago primeiro; reembolso só para Mercado Pago");

        JsonNode resultado;
        if (orderNova(pedido.getMpPreferenciaId())) {
            resultado = api.reembolsarOrder(pedido.getMpPreferenciaId(), chaveIdempotente("reembolso-order", pedidoId));
            // A resposta deve confirmar reembolso TOTAL; processed ainda não comprova isso.
            if (pedido.getMpPreferenciaId().equals(resultado.path("id").asText()) &&
                    "refunded".equals(resultado.path("status").asText()) &&
                    "refunded".equals(resultado.path("status_detail").asText())) {
                pedido.setStatusPagamento(StatusPagamento.CANCELADO);
                avisar(pedido, TipoNotificacao.PAGAMENTO_ESTORNADO);
                return Map.of("status", "REEMBOLSADO");
            }
        } else {
            if (pedido.getMpPagamentoId() == null)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Pagamento antigo sem identificador");
            resultado = api.reembolsarPagamentoLegado(pedido.getMpPagamentoId(), chaveIdempotente("reembolso-legado", pedidoId));
            if ("approved".equals(resultado.path("status").asText()) ||
                    "refunded".equals(resultado.path("status").asText())) {
                pedido.setStatusPagamento(StatusPagamento.CANCELADO);
                avisar(pedido, TipoNotificacao.PAGAMENTO_ESTORNADO);
                return Map.of("status", "REEMBOLSADO");
            }
        }
        // Manter pendente enquanto o provedor não confirmar: conciliar novamente após webhook.
        return Map.of("status", "REEMBOLSO_PENDENTE");
    }
}
