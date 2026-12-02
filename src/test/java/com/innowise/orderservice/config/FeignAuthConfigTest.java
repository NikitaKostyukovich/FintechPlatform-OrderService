package com.innowise.orderservice.config;

import feign.RequestTemplate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class FeignAuthConfigTest {

    private final FeignAuthConfig config = new FeignAuthConfig();

    @Test
    void forwardsServiceTokenAsBearer() {
        RequestTemplate template = new RequestTemplate();
        config.bearerTokenInterceptor(() -> "service-token").apply(template);
        assertEquals(List.of("Bearer service-token"), List.copyOf(template.headers().get(HttpHeaders.AUTHORIZATION)));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void omitsAuthorizationWithoutToken(String token) {
        RequestTemplate template = new RequestTemplate();
        config.bearerTokenInterceptor(() -> token).apply(template);
        assertFalse(template.headers().containsKey(HttpHeaders.AUTHORIZATION));
    }
}
