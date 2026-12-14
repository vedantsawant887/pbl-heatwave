package com.heatwave.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.List;

@Configuration
public class AppConfig {

    @Value("${weather.api.timeout-ms:15000}")
    private int weatherApiTimeoutMs;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder) {
        return builder
                .connectTimeout(Duration.ofMillis(weatherApiTimeoutMs))
                .readTimeout(Duration.ofMillis(weatherApiTimeoutMs))
                .additionalInterceptors((request, body, execution) -> {
                    HttpHeaders headers = request.getHeaders();
                    if (!headers.containsKey(HttpHeaders.USER_AGENT)) {
                        headers.set(HttpHeaders.USER_AGENT, "HeatwaveSafetySystem/1.0");
                    }
                    if (headers.getAccept().isEmpty()) {
                        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
                    }
                    return execution.execute(request, body);
                })
                .build();
    }
}
