package com.innowise.orderservice.dto.orderItem;

import java.math.BigDecimal;

public record OrderItemResponseDto(
        Long itemId,
        String itemName,
        BigDecimal unitPrice,
        Integer quantity
) {
}
