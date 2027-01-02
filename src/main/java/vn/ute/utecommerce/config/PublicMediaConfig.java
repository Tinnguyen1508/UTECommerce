package vn.ute.utecommerce.config;

import java.nio.file.Path;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class PublicMediaConfig implements WebMvcConfigurer {
    private final String mediaLocation;

    public PublicMediaConfig(@Value("${PUBLIC_MEDIA_DIR:D:/utecommerce_public_media}") String storagePath) {
        this.mediaLocation = Path.of(storagePath).toAbsolutePath().normalize().toUri().toString();
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/media/**").addResourceLocations(mediaLocation);
    }
}
