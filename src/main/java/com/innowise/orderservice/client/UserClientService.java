package com.innowise.orderservice.client;

import com.innowise.orderservice.dto.user.UserProfileDto;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class UserClientService {

    private static final Logger log = LoggerFactory.getLogger(UserClientService.class);
    private final UserServiceClient userServiceClient;

    public UserClientService(UserServiceClient userServiceClient) {
        this.userServiceClient = userServiceClient;
    }

    @Cacheable(cacheNames = "users", key = "#userId", unless = "#result.isEmpty()")
    @CircuitBreaker(name = "userService", fallbackMethod = "fallbackGetUser")
    public Optional<UserProfileDto> findUserById(Long userId) {
        return Optional.ofNullable(userServiceClient.getUserById(userId));
    }

    private Optional<UserProfileDto> fallbackGetUser(Long userId, Throwable ex) {
        log.warn("Failed to fetch user {} from user-service: {}", userId, ex.getMessage());
        return Optional.empty();
    }
}