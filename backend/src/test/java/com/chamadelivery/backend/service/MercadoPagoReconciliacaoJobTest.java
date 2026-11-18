package com.chamadelivery.backend.service;

import com.chamadelivery.backend.model.FormaPagamento;
import com.chamadelivery.backend.model.StatusPagamento;
import com.chamadelivery.backend.repository.PedidoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import java.util.List;
import static org.mockito.Mockito.*;

class MercadoPagoReconciliacaoJobTest {
    @Test void semCredenciaisNaoConsultaBancoNemProvedor() {
        MercadoPagoApi api = mock(MercadoPagoApi.class);
        PedidoRepository pedidos = mock(PedidoRepository.class);
        MercadoPagoService service = mock(MercadoPagoService.class);
        new MercadoPagoReconciliacaoJob(pedidos, service, api).conciliarPendentes();
        verifyNoInteractions(pedidos, service);
    }

    @Test void falhaEmUmPedidoNaoImpedeConsultaDoProximo() {
        MercadoPagoApi api = mock(MercadoPagoApi.class);
        PedidoRepository pedidos = mock(PedidoRepository.class);
        MercadoPagoService service = mock(MercadoPagoService.class);
        when(api.configurado()).thenReturn(true);
        when(pedidos.listarOrdersPendentes(eq(FormaPagamento.MERCADO_PAGO),
                eq(List.of(StatusPagamento.AGUARDANDO_MP, StatusPagamento.REEMBOLSO_PENDENTE)),
                eq(PageRequest.of(0, 50)))).thenReturn(List.of(2L, 3L));
        doThrow(new IllegalStateException("indisponível")).when(service).conciliarPedidoPendente(2L);
        new MercadoPagoReconciliacaoJob(pedidos, service, api).conciliarPendentes();
        verify(service).conciliarPedidoPendente(2L);
        verify(service).conciliarPedidoPendente(3L);
    }
}
