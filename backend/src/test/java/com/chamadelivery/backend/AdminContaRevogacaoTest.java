package com.chamadelivery.backend;

import com.chamadelivery.backend.model.Role;
import com.chamadelivery.backend.model.Usuario;
import com.chamadelivery.backend.repository.UsuarioRepository;
import com.chamadelivery.backend.service.JwtService;
import com.chamadelivery.backend.service.UsuarioService;
import com.chamadelivery.backend.service.TentativasLoginService;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminContaRevogacaoTest {
    private Usuario admin(long id, String email) {
        Usuario u=new Usuario();u.setId(id);u.setEmail(email);u.setNome("ADMIN teste");
        u.setRole(Role.ADMIN);u.setSessaoVersao("antiga");return u;
    }
    private UsuarioService service(UsuarioRepository repo){
        return new UsuarioService(repo,new BCryptPasswordEncoder(4),mock(JwtService.class),new TentativasLoginService());
    }
    @Test void impedeRevogarProprioAcesso() {
        UsuarioRepository repo=mock(UsuarioRepository.class);Usuario autor=admin(1L,"eu@exemplo.com");
        when(repo.findByEmail(autor.getEmail())).thenReturn(Optional.of(autor));
        when(repo.findByIdForUpdate(1L)).thenReturn(Optional.of(autor));
        assertThrows(ResponseStatusException.class,()->service(repo).revogarAdministrador(autor.getEmail(),1L));
        verify(repo,never()).saveAndFlush(any());
    }
    @Test void revogacaoRemovePermissaoEInvalidaSessao() {
        UsuarioRepository repo=mock(UsuarioRepository.class);Usuario autor=admin(1L,"eu@exemplo.com");
        Usuario antigo=admin(2L,"antigo@exemplo.com");
        when(repo.findByEmail(autor.getEmail())).thenReturn(Optional.of(autor));
        when(repo.findByIdForUpdate(2L)).thenReturn(Optional.of(antigo));
        when(repo.countByRole(Role.ADMIN)).thenReturn(2L);
        service(repo).revogarAdministrador(autor.getEmail(),2L);
        assertEquals(Role.CLIENTE,antigo.getRole());
        assertNotEquals("antiga",antigo.getSessaoVersao());
        verify(repo).saveAndFlush(antigo);
    }
}
