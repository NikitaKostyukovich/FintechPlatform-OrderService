package com.innowise.orderservice.dto.user;

public record UserProfileDto(
        Long id,
        String email,
        String firstName,
        String lastName
) {
}
