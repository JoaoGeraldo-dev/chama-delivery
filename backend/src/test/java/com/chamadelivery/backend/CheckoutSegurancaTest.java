package com.chamadelivery.backend;

import com.chamadelivery.backend.controller.PedidoController;
import com.chamadelivery.backend.dto.CheckoutPagamentoDTO;
import com.chamadelivery.backend.dto.PedidoRequestDTO;
import com.chamadelivery.backend.model.*;
import com.chamadelivery.backend.repository.*;
import com.chamadelivery.backend.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Travas testadas sem acesso ao banco ou ao Mercado Pago. */
class CheckoutSegurancaTest {

    @Test void checkoutComLojaPausadaNaoChamaPedidoService() {
        PedidoService service = mock(PedidoService.class);
        PedidoController controller = new PedidoController(service, false, false);
        Authentication auth = mock(Authentication.class);
        CheckoutPagamentoDTO dto = new CheckoutPagamentoDTO(1L, List.of(), FormaPagamento.DINHEIRO,
                null, UUID.randomUUID().toString());

        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> controller.checkout(dto, auth));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, erro.getStatusCode());
        verifyNoInteractions(service);
    }

    @Test void mercadoPagoPausadoNaoCriaPreferenciaNemPedido() {
        MercadoPagoApi api = mock(MercadoPagoApi.class);
        PedidoService pedidosService = mock(PedidoService.class);
        PedidoRepository pedidos = mock(PedidoRepository.class);
        UsuarioRepository usuarios = mock(UsuarioRepository.class);
        MercadoPagoService mp = new MercadoPagoService(api, pedidosService, pedidos, usuarios, false);
        when(api.configurado()).thenReturn(true);
        CheckoutPagamentoDTO dto = new CheckoutPagamentoDTO(1L, List.of(), FormaPagamento.MERCADO_PAGO,
                null, UUID.randomUUID().toString());

        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> mp.checkout("cliente@teste.local", dto));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, erro.getStatusCode());
        verifyNoInteractions(pedidosService, pedidos, usuarios);
        verify(api, never()).criarPreferencia(anyMap(), anyString());
    }

    @Test void mercadoPagoPausadoNaoRetomaCobranca() {
        MercadoPagoApi api = mock(MercadoPagoApi.class);
        PedidoRepository pedidos = mock(PedidoRepository.class);
        MercadoPagoService mp = new MercadoPagoService(api, mock(PedidoService.class),
                pedidos, mock(UsuarioRepository.class), false);

        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> mp.retomar(4L, "cliente@teste.local"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, erro.getStatusCode());
        verifyNoInteractions(pedidos);
    }

    @Test void adminNaoPodeCriarPedidoPelaApiMesmoSeAutenticado() {
        PedidoRepository pedidos = mock(PedidoRepository.class);
        ProdutoRepository produtos = mock(ProdutoRepository.class);
        UsuarioRepository usuarios = mock(UsuarioRepository.class);
        Usuario admin = new Usuario();
        admin.setEmail("admin@teste.local");
        admin.setRole(Role.ADMIN);
        when(usuarios.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        PedidoService service = new PedidoService(pedidos, produtos, usuarios,
                mock(EntregaService.class), mock(AsaasSandboxService.class));

        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> service.criar(admin.getEmail(), new PedidoRequestDTO()));
        assertEquals(HttpStatus.FORBIDDEN, erro.getStatusCode());
        verifyNoInteractions(pedidos, produtos);
    }

    @Test void motoboyNaoPodeCriarPedidoPelaApi() {
        PedidoRepository pedidos = mock(PedidoRepository.class);
        ProdutoRepository produtos = mock(ProdutoRepository.class);
        UsuarioRepository usuarios = mock(UsuarioRepository.class);
        Usuario motoboy = new Usuario();
        motoboy.setEmail("entregador@teste.local");
        motoboy.setRole(Role.ENTREGADOR);
        when(usuarios.findByEmail(motoboy.getEmail())).thenReturn(Optional.of(motoboy));
        PedidoService service = new PedidoService(pedidos, produtos, usuarios,
                mock(EntregaService.class), mock(AsaasSandboxService.class));

        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> service.criar(motoboy.getEmail(), new PedidoRequestDTO()));
        assertEquals(HttpStatus.FORBIDDEN, erro.getStatusCode());
        verifyNoInteractions(pedidos, produtos);
    }
}
