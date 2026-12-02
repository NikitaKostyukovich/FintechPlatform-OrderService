
package com.innowise.orderservice.service;

import com.innowise.orderservice.client.UserClientService;
import com.innowise.orderservice.dto.order.OrderCreateRequestDto;
import com.innowise.orderservice.dto.order.OrderResponseDto;
import com.innowise.orderservice.dto.orderItem.OrderItemRequestDto;
import com.innowise.orderservice.dto.order.OrderUpdateRequestDto;
import com.innowise.orderservice.dto.user.UserProfileDto;
import com.innowise.orderservice.entity.Item;
import com.innowise.orderservice.entity.Order;
import com.innowise.orderservice.entity.OrderItem;
import com.innowise.orderservice.entity.Status;
import com.innowise.orderservice.exception.InvalidOrderStateException;
import com.innowise.orderservice.exception.ResourceNotFoundException;
import com.innowise.orderservice.mapper.OrderMapper;
import com.innowise.orderservice.repository.ItemRepository;
import com.innowise.orderservice.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.util.ReflectionTestUtils;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ItemRepository itemRepository;

    @Mock
    private OrderMapper orderMapper;

    @Mock
    private UserClientService userClientService;

    @Mock
    private TransactionTemplate transactionTemplate;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(
                orderRepository,
                itemRepository,
                orderMapper,
                userClientService,
                transactionTemplate
        );
    }

    @Test
    void createOrder_shouldCalculateTotalPriceAndSaveOrder() {
        Item item = createItem(1L, "Keyboard", "100.00");

        when(itemRepository.findAllById(List.of(1L)))
                .thenReturn(List.of(item));
        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OrderCreateRequestDto request = new OrderCreateRequestDto(
                10L,
                List.of(new OrderItemRequestDto(1L, 2))
        );

        orderService.createOrder(request);

        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(captor.capture());

        Order savedOrder = captor.getValue();

        assertEquals(10L, savedOrder.getUserId());
        assertEquals(Status.CREATED, savedOrder.getStatus());
        assertEquals(new BigDecimal("200.00"), savedOrder.getTotalPrice());
        assertEquals(1, savedOrder.getOrderItems().size());
        assertEquals(2, savedOrder.getOrderItems().get(0).getQuantity());
    }

    @Test
    void createOrder_shouldMergeDuplicateItems() {
        Item item = createItem(1L, "Mouse", "25.00");

        when(itemRepository.findAllById(List.of(1L)))
                .thenReturn(List.of(item));
        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OrderCreateRequestDto request = new OrderCreateRequestDto(
                10L,
                List.of(
                        new OrderItemRequestDto(1L, 2),
                        new OrderItemRequestDto(1L, 3)
                )
        );

        orderService.createOrder(request);

        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(captor.capture());

        Order savedOrder = captor.getValue();

        assertEquals(1, savedOrder.getOrderItems().size());
        assertEquals(5, savedOrder.getOrderItems().get(0).getQuantity());
        assertEquals(new BigDecimal("125.00"), savedOrder.getTotalPrice());
    }

    @Test
    void createOrder_shouldThrowWhenItemDoesNotExist() {
        when(itemRepository.findAllById(List.of(999L)))
                .thenReturn(List.of());

        OrderCreateRequestDto request = new OrderCreateRequestDto(
                10L,
                List.of(new OrderItemRequestDto(999L, 1))
        );

        assertThrows(
                ResourceNotFoundException.class,
                () -> orderService.createOrder(request)
        );

        verify(orderRepository, never()).save(any());
    }

    @Test
    void updateOrder_shouldChangeStatus() {
        Order order = createOrder(1L, Status.CREATED);

        when(orderRepository.findByIdWithItems(1L))
                .thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OrderUpdateRequestDto request = new OrderUpdateRequestDto(
                Status.PAID,
                null
        );

        orderService.updateOrder(1L, request);

        assertEquals(Status.PAID, order.getStatus());
        verify(orderRepository).save(order);
    }

    @Test
    void updateOrder_shouldRejectItemChangesForPaidOrder() {
        Order order = createOrder(1L, Status.PAID);

        when(orderRepository.findByIdWithItems(1L))
                .thenReturn(Optional.of(order));

        OrderUpdateRequestDto request = new OrderUpdateRequestDto(
                null,
                List.of(new OrderItemRequestDto(1L, 2))
        );

        assertThrows(
                InvalidOrderStateException.class,
                () -> orderService.updateOrder(1L, request)
        );

        verify(orderRepository, never()).save(any());
        verify(itemRepository, never()).findAllById(anyList());
    }

    @Test
    void updateOrder_shouldRejectInvalidStatusTransition() {
        Order order = createOrder(1L, Status.SHIPPED);

        when(orderRepository.findByIdWithItems(1L))
                .thenReturn(Optional.of(order));

        OrderUpdateRequestDto request = new OrderUpdateRequestDto(
                Status.CREATED,
                null
        );

        assertThrows(
                InvalidOrderStateException.class,
                () -> orderService.updateOrder(1L, request)
        );

        verify(orderRepository, never()).save(any());
    }

    @Test
    void updateOrder_shouldThrowWhenOrderDoesNotExist() {
        when(orderRepository.findByIdWithItems(404L))
                .thenReturn(Optional.empty());

        OrderUpdateRequestDto request = new OrderUpdateRequestDto(
                Status.PAID,
                null
        );

        assertThrows(
                ResourceNotFoundException.class,
                () -> orderService.updateOrder(404L, request)
        );

        verify(orderRepository, never()).save(any());
    }

    @Test
    void deleteOrder_shouldDeleteExistingOrder() {
        Order order = createOrder(1L, Status.CREATED);

        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(order));

        orderService.deleteOrder(1L);

        verify(orderRepository).delete(order);
    }

    @Test
    void deleteOrder_shouldThrowWhenOrderDoesNotExist() {
        when(orderRepository.findById(404L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> orderService.deleteOrder(404L)
        );

        verify(orderRepository, never()).delete(any(Order.class));
    }

    @Test
    void getOrderById_shouldIncludeUserProfile() {
        executeReadTransaction();
        Order order = createOrder(1L, Status.CREATED);
        UserProfileDto user = new UserProfileDto(10L, "buyer@example.com", "Ada", "Lane");
        OrderResponseDto response = responseFor(user);
        when(orderRepository.findByIdWithItems(1L)).thenReturn(Optional.of(order));
        when(userClientService.findUserById(10L)).thenReturn(Optional.of(user));
        when(orderMapper.toOrderResponse(order, user, false)).thenReturn(response);

        assertSame(response, orderService.getOrderById(1L));
        verify(transactionTemplate).setReadOnly(true);
    }

    @Test
    void getOrderById_shouldThrowWhenOrderDoesNotExist() {
        executeReadTransaction();
        when(orderRepository.findByIdWithItems(404L)).thenReturn(Optional.empty());

        ResourceNotFoundException error = assertThrows(ResourceNotFoundException.class,
                () -> orderService.getOrderById(404L));

        assertTrue(error.getMessage().contains("404"));
        verifyNoInteractions(userClientService, orderMapper);
    }

    @Test
    void getOrders_shouldPreservePaginationWhenUserProfileIsUnavailable() {
        executeReadTransaction();
        PageRequest pageable = PageRequest.of(1, 2);
        Order order = createOrder(1L, Status.CREATED);
        OrderResponseDto response = responseFor(null);
        when(orderRepository.findAll(ArgumentMatchers.<Specification<Order>>any(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(order), pageable, 3));
        when(userClientService.findUserById(10L)).thenReturn(Optional.empty());
        when(orderMapper.toOrderResponse(order, null, true)).thenReturn(response);

        Page<OrderResponseDto> results = orderService.getOrders(10L, Status.CREATED,
                LocalDateTime.of(2026, 1, 1, 0, 0), LocalDateTime.of(2026, 1, 2, 0, 0), pageable);

        assertEquals(List.of(response), results.getContent());
        assertEquals(pageable, results.getPageable());
        assertEquals(3, results.getTotalElements());
    }

    @Test
    void getOrdersByUserId_shouldReturnEmptyPageForUserWithoutOrders() {
        executeReadTransaction();
        PageRequest pageable = PageRequest.of(0, 10);
        when(orderRepository.findAllByUserId(10L, pageable)).thenReturn(Page.empty(pageable));

        assertEquals(Page.empty(pageable), orderService.getOrdersByUserId(10L, pageable));
        verifyNoInteractions(userClientService, orderMapper);
    }

    @Test
    void updateOrder_shouldSyncItemsAndRecalculateTotal() {
        Item changed = createItem(1L, "Keyboard", "100.00");
        Item removed = createItem(2L, "Mouse", "25.00");
        Item added = createItem(3L, "Cable", "10.00");
        Item unchanged = createItem(4L, "Adapter", "15.00");
        Order order = createOrder(1L, Status.CREATED);
        OrderItem existing = addOrderItem(order, changed, 1);
        addOrderItem(order, changed, 1);
        addOrderItem(order, removed, 1);
        OrderItem retained = addOrderItem(order, unchanged, 2);
        when(orderRepository.findByIdWithItems(1L)).thenReturn(Optional.of(order));
        when(itemRepository.findAllById(List.of(1L, 3L, 4L))).thenReturn(List.of(changed, added, unchanged));
        when(orderRepository.save(order)).thenReturn(order);

        orderService.updateOrder(1L, new OrderUpdateRequestDto(null, List.of(
                new OrderItemRequestDto(1L, 2), new OrderItemRequestDto(3L, 1),
                new OrderItemRequestDto(4L, 2))));

        assertEquals(3, order.getOrderItems().size());
        assertSame(existing, order.getOrderItems().get(0));
        assertEquals(2, existing.getQuantity());
        assertSame(retained, order.getOrderItems().get(1));
        assertEquals(2, retained.getQuantity());
        OrderItem newItem = order.getOrderItems().get(2);
        assertSame(added, newItem.getItem());
        assertSame(order, newItem.getOrder());
        assertEquals(1, newItem.getQuantity());
        assertEquals(new BigDecimal("240.00"), order.getTotalPrice());
        verify(orderRepository).save(order);
    }

    private void executeReadTransaction() {
        when(transactionTemplate.execute(any())).thenAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(mock(TransactionStatus.class));
        });
    }

    private OrderResponseDto responseFor(UserProfileDto user) {
        return new OrderResponseDto(1L, 10L, Status.CREATED, BigDecimal.ZERO,
                List.of(), user, user == null, null, null);
    }

    private OrderItem addOrderItem(Order order, Item item, int quantity) {
        OrderItem orderItem = new OrderItem();
        orderItem.setOrder(order);
        orderItem.setItem(item);
        orderItem.setQuantity(quantity);
        order.getOrderItems().add(orderItem);
        return orderItem;
    }

    private Item createItem(Long id, String name, String price) {
        Item item = new Item();
        ReflectionTestUtils
                .setField(item, "id", id);
        item.setName(name);
        item.setPrice(new BigDecimal(price));
        return item;
    }

    private Order createOrder(Long id, Status status) {
        Order order = new Order();
        ReflectionTestUtils
                .setField(order, "id", id);
        order.setUserId(10L);
        order.setStatus(status);
        order.setTotalPrice(BigDecimal.ZERO);
        return order;
    }
}
