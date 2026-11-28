package com.spectrumsim.config;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * CORS: lets the browser call the API from the frontend's origin (e.g. http://localhost:5173),
 * which is a different origin than the API itself.
 * <p>
 * Allowed origins come from {@code CORS_ALLOWED_ORIGINS} (comma-separated). Spring Security picks up
 * this {@link CorsConfigurationSource} bean through {@code http.cors(...)} in {@link SecurityConfig}.
 */
@Configuration
public class CorsConfig {

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins}") List<String> allowedOrigins) {
        List<String> origins = allowedOrigins.stream().map(String::trim).filter(o -> !o.isEmpty()).toList();
        if (origins.isEmpty()) {
            throw new IllegalStateException("app.cors.allowed-origins (CORS_ALLOWED_ORIGINS) must not be empty");
        }
        if (origins.contains("*")) {
            // A wildcard would let any website call the API from a user's browser
            throw new IllegalStateException("Wildcard '*' is not allowed in CORS_ALLOWED_ORIGINS; list exact origins");
        }

        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", CorrelationIdFilter.HEADER_NAME));
        // Let frontend JavaScript read the correlation ID from responses
        config.setExposedHeaders(List.of(CorrelationIdFilter.HEADER_NAME));
        // Tokens travel in the Authorization header, not cookies, so credentials mode is not needed
        config.setAllowCredentials(false);
        // Browsers may cache the preflight (OPTIONS) answer for 1 hour
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
