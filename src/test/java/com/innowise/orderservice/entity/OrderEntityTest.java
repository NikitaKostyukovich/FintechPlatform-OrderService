package com.innowise.orderservice.entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashSet;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class OrderEntityTest {

    @ParameterizedTest
    @MethodSource("entityFactories")
    void identityIsStableWhenPersistenceAssignsAnId(Supplier<?> factory) {
        Object entity = factory.get();
        Object sameId = factory.get();
        Object otherId = factory.get();
        assertTrue(entity.equals(entity));
        assertNotEquals(entity, sameId);
        assertNotEquals(entity, null);
        assertNotEquals(entity, 10L);

        var entities = new HashSet<>();
        entities.add(entity);
        ReflectionTestUtils.setField(entity, "id", 10L);
        ReflectionTestUtils.setField(sameId, "id", 10L);
        ReflectionTestUtils.setField(otherId, "id", 20L);

        assertEquals(entity, sameId);
        assertEquals(sameId, entity);
        assertNotEquals(entity, otherId);
        assertTrue(entities.contains(sameId));
    }

    @Test
    void addingAndRemovingAnOrderItemUpdatesBothSides() {
        Order order = new Order();
        OrderItem item = new OrderItem();

        order.addOrderItem(item);

        assertSame(order, item.getOrder());
        assertEquals(1, order.getOrderItems().size());
        assertSame(item, order.getOrderItems().getFirst());

        order.removeOrderItem(item);

        assertTrue(order.getOrderItems().isEmpty());
        assertNull(item.getOrder());
    }

    static Stream<Supplier<?>> entityFactories() {
        return Stream.of(Order::new, OrderItem::new, Item::new);
    }
}
