package com.overseas.purchase.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 跨域配置
 * 
 * @author System
 */
@Configuration
public class CorsConfig {

    private final List<String> allowedOrigins;

    public CorsConfig(@Value("${cors.allowed-origins}") String configuredOrigins) {
        this.allowedOrigins = parseOrigins(configuredOrigins);
    }

    @Bean
    public CorsFilter corsFilter() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.addAllowedHeader("*");
        config.setExposedHeaders(Arrays.asList("Content-Disposition", "Content-Type"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        
        return new CorsFilter(source);
    }

    private List<String> parseOrigins(String configuredOrigins) {
        if (configuredOrigins == null || configuredOrigins.trim().isEmpty()) {
            throw new IllegalArgumentException("cors.allowed-origins must contain at least one explicit origin");
        }
        List<String> origins = Arrays.stream(configuredOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .map(this::validateOrigin)
                .distinct()
                .collect(Collectors.toList());
        if (origins.isEmpty()) {
            throw new IllegalArgumentException("cors.allowed-origins must contain at least one explicit origin");
        }
        return origins;
    }

    private String validateOrigin(String origin) {
        if (origin.contains("*")) {
            throw new IllegalArgumentException("wildcard CORS origins are not allowed with credentials");
        }
        URI uri;
        try {
            uri = URI.create(origin);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("invalid CORS origin", e);
        }
        boolean validScheme = "https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme());
        if (!validScheme || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getPath() != null && !uri.getPath().isEmpty()
                || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException("CORS origins must be absolute HTTP(S) origins without a path");
        }
        return origin;
    }
}
