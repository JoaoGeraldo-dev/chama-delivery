package com.chamadelivery.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;
import jakarta.servlet.MultipartConfigElement;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import java.nio.file.Path;

@Configuration
public class ImagemProdutoConfig implements WebMvcConfigurer {
    /** Fotos ficam fora do projeto e não são substituídas pelos ZIPs. Faça backup desta pasta. */
    public static Path diretorio() {
        return Path.of(System.getProperty("user.home"), "chama-delivery-uploads", "produtos").toAbsolutePath().normalize();
    }

    // O padrão do Spring limita upload a 1 MB; liberamos até 3 MB com margem de formulário.
    @Bean
    public MultipartConfigElement chamaUploadLimits() {
        return new MultipartConfigElement("", 4L * 1024 * 1024, 4L * 1024 * 1024, 0);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String local = diretorio().toUri().toString();
        if (!local.endsWith("/")) local += "/";
        registry.addResourceHandler("/media/produtos/**")
                .addResourceLocations(local);
    }
}
