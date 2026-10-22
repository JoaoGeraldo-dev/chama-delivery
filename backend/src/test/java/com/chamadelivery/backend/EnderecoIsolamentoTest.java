package com.chamadelivery.backend;

import com.chamadelivery.backend.model.Endereco;
import com.chamadelivery.backend.model.Usuario;
import com.chamadelivery.backend.repository.EnderecoRepository;
import com.chamadelivery.backend.repository.ZonaEntregaRepository;
import com.chamadelivery.backend.repository.UsuarioRepository;
import com.chamadelivery.backend.service.EntregaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Verifica que o usuário A jamais consulta o endereço do usuário B. */
class EnderecoIsolamentoTest {
    private final EnderecoRepository enderecos = mock(EnderecoRepository.class);
    private final ZonaEntregaRepository zonas = mock(ZonaEntregaRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final EntregaService service = new EntregaService(enderecos, zonas, usuarios);

    @BeforeEach
    void configurarContas() {
        Usuario a = new Usuario();
        a.setId(11L); a.setEmail("cliente-a@teste.local");
        Usuario b = new Usuario();
        b.setId(22L); b.setEmail("cliente-b@teste.local");
        when(usuarios.findByEmail(a.getEmail())).thenReturn(Optional.of(a));
        when(usuarios.findByEmail(b.getEmail())).thenReturn(Optional.of(b));
    }

    @Test
    void cadaClienteListaApenasSeusEnderecos() {
        Endereco enderecoA = new Endereco(); enderecoA.setId(101L); enderecoA.setLogradouro("Rua A");
        Endereco enderecoB = new Endereco(); enderecoB.setId(202L); enderecoB.setLogradouro("Rua B");
        when(enderecos.findByUsuarioIdOrderByIdDesc(11L)).thenReturn(List.of(enderecoA));
        when(enderecos.findByUsuarioIdOrderByIdDesc(22L)).thenReturn(List.of(enderecoB));

        var listaA = service.meusEnderecos("cliente-a@teste.local");
        var listaB = service.meusEnderecos("cliente-b@teste.local");

        assertEquals(List.of(101L), listaA.stream().map(e -> e.id()).toList());
        assertEquals(List.of(202L), listaB.stream().map(e -> e.id()).toList());
        verify(enderecos).findByUsuarioIdOrderByIdDesc(11L);
        verify(enderecos).findByUsuarioIdOrderByIdDesc(22L);
    }

    @Test
    void naoPermiteConsultarEnderecoDeOutroCliente() {
        when(enderecos.findByIdAndUsuarioId(202L,11L)).thenReturn(Optional.empty());
        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> service.meuEndereco("cliente-a@teste.local",202L));
        assertEquals(HttpStatus.NOT_FOUND, erro.getStatusCode());
        verify(enderecos,never()).findById(202L);
    }

    @Test
    void naoPermiteExcluirEnderecoDeOutroCliente() {
        when(enderecos.findByIdAndUsuarioId(202L,11L)).thenReturn(Optional.empty());
        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> service.apagarEndereco("cliente-a@teste.local",202L));
        assertEquals(HttpStatus.NOT_FOUND, erro.getStatusCode());
        verify(enderecos, never()).delete(any(Endereco.class));
    }
}
