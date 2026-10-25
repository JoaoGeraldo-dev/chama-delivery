package com.chamadelivery.backend.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Iterator;
import java.util.Locale;

@Service
public class FotoPerfilService {
    private static final long TAMANHO_MAXIMO = 2L * 1024 * 1024;
    private static final long PIXELS_MAXIMOS = 4_000_000L;
    private static final int LADO = 320;

    private Path diretorio() {
        return Path.of(System.getProperty("user.home"), "chama-delivery-uploads", "perfis").toAbsolutePath().normalize();
    }
    private Path foto(Long id) {
        return diretorio().resolve("usuario-" + id + ".png");
    }
    public boolean existe(Long id) {
        return Files.isRegularFile(foto(id));
    }
    public byte[] ler(Long id) {
        try {
            Path arquivo = foto(id);
            if (!Files.isRegularFile(arquivo)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Foto não cadastrada");
            return Files.readAllBytes(arquivo);
        } catch (ResponseStatusException e) {
            throw e;
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Não foi possível carregar a foto", e);
        }
    }
    public void excluir(Long id) {
        try {
            Files.deleteIfExists(foto(id));
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Não foi possível excluir a foto", e);
        }
    }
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
                Files.createDirectories(diretorio());
                Path temporario = Files.createTempFile(diretorio(), "foto-", ".png");
                try {
                    if (!ImageIO.write(miniatura, "png", temporario.toFile()))
                        throw new IOException("Falha ao converter imagem");
                    Files.move(temporario, foto(id), StandardCopyOption.REPLACE_EXISTING);
                } finally { Files.deleteIfExists(temporario); }
            } finally { reader.dispose(); }
        } catch (ResponseStatusException e) {
            throw e;
        } catch (IOException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Falha ao enviar imagem", e);
        }
    }
}
