package com.heatwave.config;

import jakarta.servlet.SessionCookieConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.server.Cookie.SameSite;
import org.springframework.boot.web.servlet.ServletContextInitializer;
import org.springframework.boot.web.servlet.server.CookieSameSiteSupplier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;

    @Value("${ALLOWED_ORIGIN:}")
    private String allowedOrigin;

    public WebMvcConfig(AuthInterceptor authInterceptor) {
        this.authInterceptor = authInterceptor;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        List<String> originPatterns = new ArrayList<>();
        originPatterns.add("http://localhost:*");
        originPatterns.add("http://127.0.0.1:*");

        for (String origin : parseOrigins(allowedOrigin)) {
            originPatterns.add(origin);
        }

        registry.addMapping("/api/**")
                .allowedOriginPatterns(originPatterns.toArray(String[]::new))
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }

    @Bean
    public CookieSameSiteSupplier sessionCookieSameSiteSupplier(
            @Value("${SESSION_COOKIE_SAME_SITE:}") String configuredSameSite) {
        SameSite sameSite;
        if (configuredSameSite != null && !configuredSameSite.isBlank()) {
            sameSite = SameSite.valueOf(configuredSameSite.trim().toUpperCase());
        } else if (hasNonLocalhostOrigin(allowedOrigin)) {
            // Cross-site requests from a separately hosted frontend require SameSite=None
            sameSite = SameSite.NONE;
        } else {
            sameSite = SameSite.LAX;
        }
        return CookieSameSiteSupplier.of(sameSite).whenHasName("JSESSIONID");
    }

    @Bean
    public ServletContextInitializer sessionCookieInitializer(
            @Value("${SESSION_COOKIE_SECURE:}") String configuredSecure) {
        return servletContext -> {
            SessionCookieConfig cookieConfig = servletContext.getSessionCookieConfig();
            if (configuredSecure != null && !configuredSecure.isBlank()) {
                cookieConfig.setSecure(Boolean.parseBoolean(configuredSecure.trim()));
            } else if (hasNonLocalhostOrigin(allowedOrigin)) {
                // SameSite=None cookies are rejected by browsers unless Secure=true
                cookieConfig.setSecure(true);
            }
        };
    }

    private static List<String> parseOrigins(String rawOrigins) {
        List<String> origins = new ArrayList<>();
        if (rawOrigins == null || rawOrigins.isBlank()) {
            return origins;
        }
        for (String entry : rawOrigins.split(",")) {
            String trimmed = entry.trim();
            while (trimmed.endsWith("/")) {
                trimmed = trimmed.substring(0, trimmed.length() - 1);
            }
            if (!trimmed.isEmpty()) {
                origins.add(trimmed);
            }
        }
        return origins;
    }

    private static boolean hasNonLocalhostOrigin(String rawOrigins) {
        for (String origin : parseOrigins(rawOrigins)) {
            try {
                String host = URI.create(origin).getHost();
                if (host == null || (!"localhost".equalsIgnoreCase(host) && !"127.0.0.1".equals(host))) {
                    return true;
                }
            } catch (IllegalArgumentException ex) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/**");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/");
    }
}
