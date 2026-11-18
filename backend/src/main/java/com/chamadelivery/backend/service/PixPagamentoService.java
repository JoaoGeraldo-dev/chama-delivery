package com.chamadelivery.backend.service;

import com.chamadelivery.backend.dto.PixResponseDTO;
import com.chamadelivery.backend.model.*;
import com.chamadelivery.backend.repository.PedidoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

@Service
public class PixPagamentoService {
    private final PedidoRepository pedidos;
    private final AsaasSandboxService asaas;
    private NotificacoesService notificacoes;
    @org.springframework.beans.factory.annotation.Autowired
    public void setNotificacoes(NotificacoesService notificacoes) { this.notificacoes = notificacoes; }
    public PixPagamentoService(PedidoRepository pedidos, AsaasSandboxService asaas) {
        this.pedidos=pedidos;this.asaas=asaas;
    }
    public boolean sandboxHabilitado() { return asaas.habilitado(); }

    /** Etapa separada: estoque reservado no checkout; QR Code é solicitado depois.
        Sandbox apenas: criação remota e persistência local ainda exigem homologação de falhas de rede. */
    @Transactional
    public PixResponseDTO iniciar(Long pedidoId,String email,String cpfInformado) {
        if (!asaas.habilitado()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Pix indisponível");
        if (cpfInformado == null || !cpfInformado.replaceAll("\\D","").matches("[0-9]{11}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Informe CPF válido do pagador");
        Pedido pedido=pedidos.findByIdForUpdate(pedidoId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND,"Pedido não encontrado"));
        if (!pedido.getUsuario().getEmail().equals(email))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Pedido não encontrado");
        if (pedido.getFormaPagamento()!=FormaPagamento.PIX || pedido.getStatus()==PedidoStatus.CANCELADO)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Pedido não pode receber Pix");
        if (pedido.getStatusPagamento()!=StatusPagamento.AGUARDANDO_PIX &&
            pedido.getStatusPagamento()!=StatusPagamento.PAGO)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Status Pix incompatível");
        if (pedido.getAsaasPagamentoId()==null) {
            var comprador=pedido.getUsuario();
            String customer=asaas.cadastrarCliente(comprador.getNome(),comprador.getEmail(),cpfInformado.replaceAll("\\D",""));
            String pagamentoId=asaas.criarCobranca(customer,pedido.getTotal(),pedido.getId());
            pedido.setAsaasPagamentoId(pagamentoId);
            pedidos.saveAndFlush(pedido);
        }
        Map<String,Object> qr=asaas.qrCode(pedido.getAsaasPagamentoId());
        return new PixResponseDTO(String.valueOf(qr.get("payload")),
            qr.get("encodedImage") instanceof String img?img:null,
            pedido.getStatusPagamento().name());
    }

    @Transactional
    public void processarWebhook(String token, Map<String,Object> event) {
        if (!asaas.habilitado() || token==null ||
            !MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8),
                                   asaas.webhookToken().getBytes(StandardCharsets.UTF_8)))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Webhook não autorizado");
        Object raw=event==null?null:event.get("payment");
        if (!(raw instanceof Map<?,?> payment) || !(payment.get("id") instanceof String providerId))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Evento inválido");
        Object tipo=event.get("event");
        if (!(tipo instanceof String eventType)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Evento inválido");
        if (!eventType.equals("PAYMENT_RECEIVED") && !eventType.equals("PAYMENT_CONFIRMED") &&
            !eventType.equals("PAYMENT_REFUNDED")) return;
        Pedido pedido=pedidos.findByAsaasPagamentoIdForUpdate(providerId).orElse(null);
        if (pedido==null) return; // Evento desconhecido: não muda outro pedido.
        if (pedido.getFormaPagamento()!=FormaPagamento.PIX) return;
        // Verificação adicional de identidade, valor e método, não apenas assinatura do webhook.
        if (!"PIX".equals(payment.get("billingType")) ||
            !(payment.get("externalReference") instanceof String ref) ||
            !ref.equals("CHAMA-PEDIDO-"+pedido.getId()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Cobrança Pix não corresponde ao pedido");
        BigDecimal valor;
        try {valor=new BigDecimal(String.valueOf(payment.get("value")));}
        catch(Exception e){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Valor de Pix inválido");}
        if (valor.compareTo(pedido.getTotal())!=0)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Valor de Pix divergente");
        if (eventType.equals("PAYMENT_REFUNDED")) {
            pedido.setStatusPagamento(StatusPagamento.CANCELADO);
            return;
        }
        if(pedido.getStatusPagamento()==StatusPagamento.PAGO) return;
        if(pedido.getStatus()==PedidoStatus.CANCELADO) {
            pedido.setStatusPagamento(StatusPagamento.REEMBOLSO_PENDENTE);
            return;
        }
        pedido.setStatusPagamento(StatusPagamento.PAGO);
        pedido.setPagamentoEm(LocalDateTime.now());
        if (notificacoes != null) notificacoes.registrar(pedido, TipoNotificacao.PAGAMENTO_APROVADO);
    }
}
