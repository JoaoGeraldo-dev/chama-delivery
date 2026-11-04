package com.chamadelivery.backend.service;

import com.chamadelivery.backend.config.ImagemProdutoConfig;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.core.env.Environment;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.UUID;

@Service
public class ImagemProdutoService {
    private final Environment ambiente;
    public ImagemProdutoService(Environment ambiente) { this.ambiente = ambiente; }
    private static final long LIMITE_BYTES = 3L * 1024 * 1024;
    private static final long LIMITE_PIXELS = 10_000_000L;

    public String salvar(MultipartFile arquivo) {
        // Render Free não tem disco persistente: upload local seria perdido após redeploy.
        if (java.util.Arrays.asList(ambiente.getActiveProfiles()).contains("render")
                && !"true".equalsIgnoreCase(ambiente.getProperty("chama.upload-disco-persistente", "false")))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Render sem disco persistente: envie a imagem ao Cloudinary e cole a URL HTTPS no cadastro");
        if (arquivo == null || arquivo.isEmpty() || arquivo.getSize() > LIMITE_BYTES)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A foto precisa ter até 3 MB (JPG ou PNG)");

        // Verifica formato real e dimensões antes de decodificar; não confia na extensão fornecida.
        try (InputStream input = arquivo.getInputStream(); ImageInputStream imageStream = ImageIO.createImageInputStream(input)) {
            if (imageStream == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Imagem inválida");
            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageStream);
            if (!readers.hasNext()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Formato de imagem inválido");
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName().toLowerCase(java.util.Locale.ROOT);
                if (!format.equals("png") && !format.equals("jpeg") && !format.equals("jpg"))
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Somente JPG e PNG são aceitos");
                reader.setInput(imageStream, true, true);
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || (long)width * height > LIMITE_PIXELS)
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dimensões da foto são muito grandes");
                BufferedImage image = reader.read(0);
                if (image == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Imagem inválida");
                String extension = format.equals("png") ? "png" : "jpg";
                if (extension.equals("jpg") && image.getColorModel().hasAlpha()) {
                    BufferedImage opaque = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
                    java.awt.Graphics2D graphics = opaque.createGraphics();
                    try { graphics.setColor(java.awt.Color.WHITE); graphics.fillRect(0, 0, width, height); graphics.drawImage(image, 0, 0, null); }
                    finally { graphics.dispose(); }
                    image = opaque;
                }
                Path directory = ImagemProdutoConfig.diretorio();
                Files.createDirectories(directory);
                String name = UUID.randomUUID() + "." + extension;
                Path target = directory.resolve(name);
                // Reescreve o conteúdo, descartando metadados e conteúdo indevido do arquivo original.
                boolean ok = ImageIO.write(image, extension.equals("jpg") ? "jpeg" : "png", target.toFile());
                if (!ok) { Files.deleteIfExists(target); throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Não foi possível converter a imagem"); }
                return "/media/produtos/" + name;
            } finally { reader.dispose(); }
        } catch (ResponseStatusException e) {
            throw e;
        } catch (IOException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Não foi possível salvar a foto", e);
        }
    }
}
