package com.chamadelivery.backend.service;

import com.chamadelivery.backend.model.FormaPagamento;
import com.chamadelivery.backend.model.StatusPagamento;
import com.chamadelivery.backend.repository.PedidoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.util.List;

/**
 * Recupera eventos perdidos sem confiar em redirecionamentos ou notificações do navegador.
 * É opcional e só deve ser habilitado quando credenciais e webhook estiverem configurados.
 * Uma falha individual não interrompe a verificação dos outros pedidos.
 */
@Component
@ConditionalOnProperty(name = "chama.mp.reconciliacao-habilitada", havingValue = "true")
public class MercadoPagoReconciliacaoJob {
    private static final Logger log = LoggerFactory.getLogger(MercadoPagoReconciliacaoJob.class);
    private final PedidoRepository pedidos;
    private final MercadoPagoService pagamento;
    private final MercadoPagoApi api;

    public MercadoPagoReconciliacaoJob(PedidoRepository pedidos,
                                      MercadoPagoService pagamento, MercadoPagoApi api) {
        this.pedidos = pedidos;
        this.pagamento = pagamento;
        this.api = api;
    }

    @Scheduled(fixedDelayString = "${chama.mp.reconciliacao-intervalo-ms:300000}",
               initialDelayString = "${chama.mp.reconciliacao-inicio-ms:60000}")
    public void conciliarPendentes() {
        if (!api.configurado()) return;
        List<Long> ids = new java.util.ArrayList<>(pedidos.listarOrdersPendentes(FormaPagamento.MERCADO_PAGO,
                List.of(StatusPagamento.AGUARDANDO_MP, StatusPagamento.REEMBOLSO_PENDENTE),
                PageRequest.of(0, 50)));
        ids.addAll(pedidos.listarOrdersPendentes(FormaPagamento.MERCADO_PAGO_PIX,
                List.of(StatusPagamento.AGUARDANDO_MP, StatusPagamento.REEMBOLSO_PENDENTE),
                PageRequest.of(0, 50)));
        for (Long id : ids) {
            try {
                pagamento.conciliarPedidoPendente(id);
            } catch (Exception ex) {
                // Não registrar dados do comprador, token, cabeçalhos ou retorno da API.
                log.warn("Falha na conciliação de pedido Mercado Pago #{} (tentará novamente)", id);
            }
        }
    }
}
