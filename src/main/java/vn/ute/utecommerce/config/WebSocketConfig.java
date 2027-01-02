package vn.ute.utecommerce.config;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
    private final String publicBaseUrl;

    public WebSocketConfig(@Value("${app.public-base-url:http://localhost:8080}") String publicBaseUrl) {
        this.publicBaseUrl = publicBaseUrl;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/queue");
        registry.setUserDestinationPrefix("/user");
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        List<String> origins = new ArrayList<>();
        origins.add("http://localhost:*");
        origins.add("https://localhost:*");
        origins.add("http://127.0.0.1:*");
        origins.add("https://127.0.0.1:*");
        if (publicBaseUrl != null && !publicBaseUrl.isBlank()) {
            try {
                URI uri = URI.create(publicBaseUrl.trim());
                if (uri.getScheme() != null && uri.getHost() != null) {
                    String origin = uri.getScheme() + "://" + uri.getHost() + (uri.getPort() > 0 ? ":" + uri.getPort() : "");
                    if (!origins.contains(origin)) origins.add(origin);
                }
            } catch (IllegalArgumentException ignored) {}
        }
        registry.addEndpoint("/ws")
            .setAllowedOriginPatterns(origins.toArray(String[]::new));
    }
}
