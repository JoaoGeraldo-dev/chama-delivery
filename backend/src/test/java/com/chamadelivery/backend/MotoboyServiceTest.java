package com.chamadelivery.backend;

import com.chamadelivery.backend.dto.ConfirmarEntregaDTO;
import com.chamadelivery.backend.model.*;
import com.chamadelivery.backend.repository.PedidoRepository;
import com.chamadelivery.backend.repository.UsuarioRepository;
import com.chamadelivery.backend.service.MotoboyService;
import com.chamadelivery.backend.service.PedidoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Testes unitários: o banco MySQL não é necessário para estas regras. */
class MotoboyServiceTest {
    private PedidoRepository pedidos;
    private MotoboyService service;
    private Usuario entregador;
    private Pedido pedido;

    @BeforeEach
    void configurar() {
        pedidos = mock(PedidoRepository.class);
        service = new MotoboyService(mock(UsuarioRepository.class), pedidos,
                mock(PedidoService.class), mock(PasswordEncoder.class));
        entregador = new Usuario();
        entregador.setId(10L);
        entregador.setEmail("motoboy@teste.com");
        entregador.setRole(Role.ENTREGADOR);
        pedido = new Pedido();
        pedido.setId(7L);
        pedido.setEntregador(entregador);
        pedido.setStatus(PedidoStatus.SAIU_PARA_ENTREGA);
        pedido.setItens(List.of());
        when(pedidos.findByIdForUpdate(7L)).thenReturn(Optional.of(pedido));
    }

    @Test
    void naoConfirmaPedidoDeOutroMotoboy() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.confirmarEntrega(7L, "outro@teste.com", new ConfirmarEntregaDTO(true)));
        assertEquals(404, exception.getStatusCode().value());
        assertEquals(PedidoStatus.SAIU_PARA_ENTREGA, pedido.getStatus());
        verify(pedidos, never()).saveAndFlush(any());
    }

    @Test
    void naoConfirmaPedidoAntesDeSairParaEntrega() {
        pedido.setStatus(PedidoStatus.EM_PREPARO);
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.confirmarEntrega(7L, entregador.getEmail(), new ConfirmarEntregaDTO(true)));
        assertEquals(409, exception.getStatusCode().value());
    }

    @Test
    void exigeConferenciaParaBebidaAlcoolica() {
        Produto p = new Produto();
        p.setAlcoolico(true);
        ItemPedido item = new ItemPedido();
        item.setProduto(p);
        pedido.setItens(List.of(item));
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.confirmarEntrega(7L, entregador.getEmail(), new ConfirmarEntregaDTO(false)));
        assertEquals(409, exception.getStatusCode().value());
        assertEquals(PedidoStatus.SAIU_PARA_ENTREGA, pedido.getStatus());
        verify(pedidos, never()).saveAndFlush(any());
    }

    @Test
    void permiteEntregaSemAlcoolSemMarcarConferencia() {
        when(pedidos.saveAndFlush(any(Pedido.class))).thenAnswer(i -> i.getArgument(0));
        service.confirmarEntrega(7L, entregador.getEmail(), new ConfirmarEntregaDTO(false));
        assertEquals(PedidoStatus.ENTREGUE, pedido.getStatus());
        assertNotNull(pedido.getDataEntregaConfirmada());
    }
}
