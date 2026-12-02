package com.innowise.orderservice.mapper;

import com.innowise.orderservice.dto.orderItem.OrderItemResponseDto;
import com.innowise.orderservice.dto.user.UserProfileDto;
import com.innowise.orderservice.entity.Item;
import com.innowise.orderservice.entity.Order;
import com.innowise.orderservice.entity.OrderItem;
import com.innowise.orderservice.entity.Status;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class OrderMapperTest {

    private final OrderMapper mapper = Mappers.getMapper(OrderMapper.class);

    @Test
    void mapsOrderWithItemsAndUserProfile() {
        Order order = new Order();
        ReflectionTestUtils.setField(order, "id", 1L);
        order.setUserId(10L);
        order.setStatus(Status.PAID);
        order.setTotalPrice(new BigDecimal("25.00"));

        Item item = new Item();
        ReflectionTestUtils.setField(item, "id", 2L);
        item.setName("Cable");
        item.setPrice(new BigDecimal("12.50"));
        OrderItem line = new OrderItem();
        line.setItem(item);
        line.setQuantity(2);
        order.getOrderItems().add(line);
        UserProfileDto user = new UserProfileDto(10L, "buyer@example.com", "Ada", "Lane");

        var response = mapper.toOrderResponse(order, user, false);

        assertEquals(1L, response.id());
        assertEquals(10L, response.userId());
        assertEquals(Status.PAID, response.status());
        assertEquals(new BigDecimal("25.00"), response.totalPrice());
        assertEquals(new OrderItemResponseDto(2L, "Cable", new BigDecimal("12.50"), 2),
                response.items().getFirst());
        assertEquals(user, response.user());
        assertFalse(response.userInfoUnavailable());
    }

    @Test
    void mapsOrderWithoutUserProfile() {
        var response = mapper.toOrderResponse(new Order(), null, true);

        assertNull(response.user());
        assertTrue(response.userInfoUnavailable());
        assertTrue(response.items().isEmpty());
    }
}
