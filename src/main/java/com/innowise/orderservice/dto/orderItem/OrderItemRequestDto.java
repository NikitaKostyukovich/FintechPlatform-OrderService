package com.innowise.orderservice.dto.orderItem;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record OrderItemRequestDto(
        @NotNull Long itemId,
        @NotNull @Min(1) Integer quantity
) {
}
