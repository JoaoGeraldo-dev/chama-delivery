package com.chamadelivery.backend;

import com.chamadelivery.backend.model.FotoPerfil;
import com.chamadelivery.backend.repository.FotoPerfilRepository;
import com.chamadelivery.backend.service.FotoPerfilService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FotoPerfilPersistenteTest {
    @Test void salvaAvatarNoBancoERecuperaPng() throws Exception {
        FotoPerfilRepository repo=mock(FotoPerfilRepository.class);
        FotoPerfilService service=new FotoPerfilService(repo);
        BufferedImage img=new BufferedImage(500,400,BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream saida=new ByteArrayOutputStream();
        ImageIO.write(img,"jpg",saida);
        service.salvar(8L,new MockMultipartFile("foto","foto.jpg","image/jpeg",saida.toByteArray()));
        var captor=org.mockito.ArgumentCaptor.forClass(FotoPerfil.class);
        verify(repo).saveAndFlush(captor.capture());
        FotoPerfil salvo=captor.getValue();
        assertEquals(8L,salvo.getUsuarioId());
        assertEquals(320,ImageIO.read(new java.io.ByteArrayInputStream(salvo.getImagemPng())).getWidth());
        when(repo.findById(8L)).thenReturn(Optional.of(salvo));
        assertArrayEquals(salvo.getImagemPng(),service.ler(8L));
    }
}
