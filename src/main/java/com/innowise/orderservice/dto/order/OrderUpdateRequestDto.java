package com.innowise.orderservice.dto.order;

import com.innowise.orderservice.dto.orderItem.OrderItemRequestDto;
import com.innowise.orderservice.entity.Status;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record OrderUpdateRequestDto(
        @NotNull Status status,
        @NotEmpty @Valid List<OrderItemRequestDto> items
) {
}
