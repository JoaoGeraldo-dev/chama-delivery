package com.chamadelivery.backend.service;

import com.chamadelivery.backend.model.FotoPerfil;
import com.chamadelivery.backend.repository.FotoPerfilRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Locale;

/** V09.5: fotos de perfil armazenadas no MySQL para sobreviver aos redeploys no Render.
 * Mantém leitura de arquivos legados locais, mas novos uploads são persistidos no banco. */
@Service
public class FotoPerfilService {
    private static final long TAMANHO_MAXIMO = 2L * 1024 * 1024;
    private static final long PIXELS_MAXIMOS = 4_000_000L;
    private static final int LADO = 320;
    private final FotoPerfilRepository fotos;

    public FotoPerfilService(FotoPerfilRepository fotos) { this.fotos = fotos; }

    private Path legado(Long id) {
        return Path.of(System.getProperty("user.home"), "chama-delivery-uploads", "perfis", "usuario-" + id + ".png");
    }
    public boolean existe(Long id) {
        return fotos.existsById(id) || Files.isRegularFile(legado(id));
    }
    public byte[] ler(Long id) {
        FotoPerfil registro = fotos.findById(id).orElse(null);
        if (registro != null) return registro.getImagemPng();
        try {
            if (!Files.isRegularFile(legado(id))) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Foto não cadastrada");
            return Files.readAllBytes(legado(id));
        } catch (ResponseStatusException e) { throw e; }
        catch (IOException e) { throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Não foi possível ler foto", e); }
    }
    @Transactional
    public void excluir(Long id) {
        fotos.deleteById(id);
        try { Files.deleteIfExists(legado(id)); }
        catch (IOException e) { throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Não foi possível excluir a foto", e); }
    }
    @Transactional
    public void salvar(Long id, MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty() || arquivo.getSize() > TAMANHO_MAXIMO)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use JPG ou PNG de até 2 MB");
        try (InputStream input = arquivo.getInputStream(); ImageInputStream stream = ImageIO.createImageInputStream(input)) {
            if (stream == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Imagem inválida");
            Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Imagem inválida");
            ImageReader reader = readers.next();
            try {
                String formato = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!formato.equals("jpeg") && !formato.equals("jpg") && !formato.equals("png"))
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Somente JPG ou PNG");
                reader.setInput(stream, true, true);
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if (width < 1 || height < 1 || (long) width * height > PIXELS_MAXIMOS)
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Imagem grande demais");
                BufferedImage original = reader.read(0);
                if (original == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Imagem inválida");
                int lado = Math.min(width, height);
                int x = (width - lado) / 2, y = (height - lado) / 2;
                BufferedImage miniatura = new BufferedImage(LADO, LADO, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = miniatura.createGraphics();
                try {
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g.drawImage(original, 0, 0, LADO, LADO, x, y, x + lado, y + lado, null);
                } finally { g.dispose(); }
                try (ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
                    if (!ImageIO.write(miniatura, "png", saida)) throw new IOException("Não foi possível converter a foto");
                    if (saida.size() > TAMANHO_MAXIMO)
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Imagem processada grande demais");
                    fotos.saveAndFlush(new FotoPerfil(id, saida.toByteArray()));
                }
            } finally { reader.dispose(); }
        } catch (ResponseStatusException e) { throw e; }
        catch (IOException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Falha ao processar a foto", e);
        }
    }
}
