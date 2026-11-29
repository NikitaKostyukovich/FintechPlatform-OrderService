package com.innowise.orderservice.dto.order;

import com.innowise.orderservice.dto.orderItem.OrderItemRequestDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record OrderCreateRequestDto(
        @NotNull Long userId,
        @NotEmpty @Valid List<OrderItemRequestDto> items
) {
}
