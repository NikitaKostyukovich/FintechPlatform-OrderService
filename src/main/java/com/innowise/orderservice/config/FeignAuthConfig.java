package com.innowise.orderservice.config;

import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;

import java.util.function.Supplier;

public class FeignAuthConfig {

    @Bean
    Supplier<String> userServiceTokenProvider(@Value("${USER_SERVICE_TOKEN:}") String token) {
        return () -> token;
    }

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