package com.innowise.orderservice.config;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;

import java.util.function.Supplier;

public class FeignAuthConfig {

    @Bean
    public RequestInterceptor bearerTokenInterceptor(Supplier<String> tokenProvider) {
        return template -> {
            String token = tokenProvider.get();
            if (token != null && !token.isBlank()) {
                template.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            }
        };
    }
}