package com.innowise.orderservice.dto.order;

import com.innowise.orderservice.dto.orderItem.OrderItemResponseDto;
import com.innowise.orderservice.dto.user.UserProfileDto;
import com.innowise.orderservice.entity.Status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponseDto(
        Long id,
        Long userId,
        Status status,
        BigDecimal totalPrice,
        List<OrderItemResponseDto> items,
        UserProfileDto user,
        boolean userInfoUnavailable,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
