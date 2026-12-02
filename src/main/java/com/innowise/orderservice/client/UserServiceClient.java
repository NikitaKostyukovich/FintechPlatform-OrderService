package com.innowise.orderservice.client;

import com.innowise.orderservice.config.FeignAuthConfig;
import com.innowise.orderservice.dto.user.UserProfileDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(
        name = "user-service",
        url = "${application.client.user-service.url}",
        configuration = FeignAuthConfig.class
)
public interface UserServiceClient {

    @GetMapping("/api/users/{id}")
    UserProfileDto getUserById(@PathVariable("id") Long id);
}