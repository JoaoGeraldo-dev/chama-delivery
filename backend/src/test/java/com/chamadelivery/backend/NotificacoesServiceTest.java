package com.chamadelivery.backend;

import com.chamadelivery.backend.model.*;
import com.chamadelivery.backend.repository.*;
import com.chamadelivery.backend.service.NotificacoesService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class NotificacoesServiceTest {
    private NotificacaoClienteRepository repo;
    private UsuarioRepository usuarios;
    private Pedido pedido;

    @BeforeEach
    void preparar() {
        repo = mock(NotificacaoClienteRepository.class);
        usuarios = mock(UsuarioRepository.class);
        Usuario cliente = new Usuario();
        cliente.setId(14L);
        cliente.setEmail("cliente@example.com");
        cliente.setRole(Role.CLIENTE);
        pedido = new Pedido();
        pedido.setId(32L);
        pedido.setUsuario(cliente);
    }

    @Test
    void pagamentoAprovadoNotificaSemEnviarEmailsNoAmbienteLocal() {
        NotificacoesService service = new NotificacoesService(repo, usuarios, false);
        service.registrar(pedido, TipoNotificacao.PAGAMENTO_APROVADO);
        ArgumentCaptor<NotificacaoCliente> captor = ArgumentCaptor.forClass(NotificacaoCliente.class);
        verify(repo).saveAndFlush(captor.capture());
        NotificacaoCliente aviso = captor.getValue();
        assertEquals("Pagamento confirmado", aviso.getTitulo());
        assertTrue(aviso.getMensagem().contains("#32"));
        assertEquals(StatusEmailNotificacao.DESATIVADO, aviso.getStatusEmail());
        assertEquals(14L, aviso.getUsuario().getId());
    }

    @Test
    void naoReenviaEventoRepetidoDoWebhook() {
        when(repo.existsByPedidoIdAndTipo(32L, TipoNotificacao.PAGAMENTO_APROVADO)).thenReturn(true);
        new NotificacoesService(repo, usuarios, true).registrar(pedido, TipoNotificacao.PAGAMENTO_APROVADO);
        verify(repo, never()).saveAndFlush(any());
    }

    @Test
    void criaAvisoDeSaidaParaEntregaEEmailPendenteQuandoAtivado() {
        new NotificacoesService(repo, usuarios, true).registrar(pedido, TipoNotificacao.SAIU_PARA_ENTREGA);
        ArgumentCaptor<NotificacaoCliente> cap=ArgumentCaptor.forClass(NotificacaoCliente.class);
        verify(repo).saveAndFlush(cap.capture());
        assertEquals(StatusEmailNotificacao.PENDENTE,cap.getValue().getStatusEmail());
        assertTrue(cap.getValue().getMensagem().contains("a caminho"));
    }

    @Test
    void usuarioNaoPodeLerNotificacaoDeOutroCliente() {
        when(usuarios.findByEmail("cliente@example.com")).thenReturn(Optional.of(pedido.getUsuario()));
        when(repo.findByIdAndUsuarioId(100L, 14L)).thenReturn(Optional.empty());
        NotificacoesService service=new NotificacoesService(repo,usuarios,false);
        assertThrows(ResponseStatusException.class, ()->service.marcarLida("cliente@example.com",100L));
        verify(repo, never()).marcarTodasLidas(anyLong());
    }

    @Test
    void listaSomenteAvisosDaContaAutenticada() {
        when(usuarios.findByEmail("cliente@example.com")).thenReturn(Optional.of(pedido.getUsuario()));
        when(repo.findTop50ByUsuarioIdOrderByCriadaEmDesc(14L)).thenReturn(List.of());
        var result = new NotificacoesService(repo,usuarios,false).listar("cliente@example.com");
        assertTrue(result.isEmpty());
        verify(repo).findTop50ByUsuarioIdOrderByCriadaEmDesc(14L);
    }
}
