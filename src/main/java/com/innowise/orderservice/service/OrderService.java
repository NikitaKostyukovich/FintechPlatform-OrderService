package com.innowise.orderservice.service;

import com.innowise.orderservice.client.UserClientService;
import com.innowise.orderservice.dto.order.OrderCreateRequestDto;
import com.innowise.orderservice.dto.order.OrderResponseDto;
import com.innowise.orderservice.dto.order.OrderUpdateRequestDto;
import com.innowise.orderservice.dto.orderItem.OrderItemRequestDto;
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
import com.innowise.orderservice.specification.OrderSpecifications;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final ItemRepository itemRepository;
    private final OrderMapper orderMapper;
    private final UserClientService userClientService;
    private final TransactionTemplate readOnlyTxTemplate;

    public OrderService(
            OrderRepository orderRepository,
            ItemRepository itemRepository,
            OrderMapper orderMapper,
            UserClientService userClientService,
            TransactionTemplate transactionTemplate
    ) {
        this.orderRepository = orderRepository;
        this.itemRepository = itemRepository;
        this.orderMapper = orderMapper;
        this.userClientService = userClientService;
        this.readOnlyTxTemplate = transactionTemplate;
        this.readOnlyTxTemplate.setReadOnly(true);
    }

    @Transactional
    public OrderResponseDto createOrder(OrderCreateRequestDto request) {
        log.info("Creating order for userId={}, itemsCount={}", request.userId(), request.items().size());
        Map<Long, Item> itemsById = loadAndValidateItems(request.items());

        Order order = new Order();
        order.setUserId(request.userId());
        order.setStatus(Status.CREATED);
        syncOrderItems(order, request.items(), itemsById);
        Order savedOrder = orderRepository.save(order);
        log.info("Order created with id={}, totalPrice={}", savedOrder.getId(), savedOrder.getTotalPrice());
        return toAggregatedResponse(savedOrder);
    }

    public OrderResponseDto getOrderById(Long id) {
        log.debug("Fetching order by id={}", id);
        Order order = readOnlyTxTemplate.execute(status ->
                orderRepository.findByIdWithItems(id)
                        .orElseThrow(() -> {
                            log.warn("Order not found with id={}", id);
                            return new ResourceNotFoundException(   "Order not found with id: " + id);
                        })
        );
        return toAggregatedResponse(order);
    }

    public Page<OrderResponseDto> getOrders(
            Long userId,
            Status status,
            LocalDateTime createdFrom,
            LocalDateTime createdTo,
            Pageable pageable
    ) {
        log.debug("Searching orders with filters: userId={}, status={}, page={}",
                userId, status, pageable.getPageNumber());

        Page<Order> ordersPage = readOnlyTxTemplate.execute(txStatus -> {
            Specification<Order> spec = Specification
                    .where(OrderSpecifications.hasUserId(userId))
                    .and(OrderSpecifications.hasStatus(status))
                    .and(OrderSpecifications.createdAtFrom(createdFrom))
                    .and(OrderSpecifications.createdAtTo(createdTo));
            return orderRepository.findAll(spec, pageable);
        });

        return ordersPage.map(this::toAggregatedResponse);
    }

    public Page<OrderResponseDto> getOrdersByUserId(Long userId, Pageable pageable) {
        log.debug("Fetching orders for userId={}, page={}", userId, pageable.getPageNumber());

        Page<Order> ordersPage = readOnlyTxTemplate.execute(txStatus ->
                orderRepository.findAllByUserId(userId, pageable)
        );

        return ordersPage.map(this::toAggregatedResponse);
    }

    @Transactional
    public OrderResponseDto updateOrder(Long id, OrderUpdateRequestDto request) {
        log.info("Updating order id={}, newStatus={}", id, request.status());

        Order order = orderRepository.findByIdWithItems(id)
                .orElseThrow(() -> {
                    log.warn("Cannot update order: not found with id={}", id);
                    return new ResourceNotFoundException("Order not found with id: " + id);
                });

        validateOrderUpdate(order, request);

        if (request.status() != null && order.getStatus() != request.status()) {
            log.info("Changing order id={} status from {} to {}", id, order.getStatus(), request.status());
            order.setStatus(request.status());
        }

        if (request.items() != null) {
            Map<Long, Item> itemsById = loadAndValidateItems(request.items());
            syncOrderItems(order, request.items(), itemsById);
        }

        Order updatedOrder = orderRepository.save(order);
        log.info("Order updated with id={}, status={}, totalPrice={}",
                updatedOrder.getId(), updatedOrder.getStatus(), updatedOrder.getTotalPrice());

        return toAggregatedResponse(updatedOrder);
    }

    @Transactional
    public void deleteOrder(Long id) {
        log.info("Soft deleting order id={}", id);
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("Cannot delete order: not found with id={}", id);
                    return new ResourceNotFoundException("Order not found with id: " + id);
                });
        orderRepository.delete(order);
        log.info("Order soft deleted with id={}", id);
    }

    private Map<Long, Item> loadAndValidateItems(List<OrderItemRequestDto> requestedItems) {
        List<Long> itemIds = requestedItems.stream()
                .map(OrderItemRequestDto::itemId)
                .distinct()
                .toList();

        Map<Long, Item> itemsById = itemRepository.findAllById(itemIds).stream()
                .collect(Collectors.toMap(Item::getId, Function.identity()));

        List<Long> missingIds = itemIds.stream()
                .filter(id -> !itemsById.containsKey(id))
                .toList();

        if (!missingIds.isEmpty()) {
            log.warn("Items not found in catalog: ids={}", missingIds);
            throw new ResourceNotFoundException("Items not found with ids: " + missingIds);
        }

        return itemsById;
    }

    private OrderResponseDto toAggregatedResponse(Order order) {
        Optional<UserProfileDto> userOpt = userClientService.findUserById(order.getUserId());
        if (userOpt.isEmpty()) {
            log.warn("User info unavailable for orderId={}, userId={}", order.getId(), order.getUserId());
        }
        return orderMapper.toOrderResponse(
                order,
                userOpt.orElse(null),
                userOpt.isEmpty()
        );
    }
    private void validateOrderUpdate(Order order, OrderUpdateRequestDto request) {
        if (request.items() != null && order.getStatus() != Status.CREATED) {
            throw new InvalidOrderStateException(
                    "Cannot modify items for order id=" + order.getId() + " in status " + order.getStatus()
            );
        }

        if (request.status() != null && !order.getStatus().canTransitionTo(request.status())) {
            throw new InvalidOrderStateException(
                    "Invalid status transition from " + order.getStatus() + " to " + request.status()
                            + " for order id=" + order.getId()
            );
        }
    }
    private void syncOrderItems(Order order,
                                List<OrderItemRequestDto> requestedItems,
                                Map<Long, Item> itemsById) {
        Map<Long, Integer> requestedQuantities = new LinkedHashMap<>();
        for (OrderItemRequestDto itemRequest : requestedItems) {
            requestedQuantities.merge(itemRequest.itemId(), itemRequest.quantity(), Integer::sum);
        }

        Set<Long> keptItemIds = new HashSet<>();
        Iterator<OrderItem> iterator = order.getOrderItems().iterator();
        while (iterator.hasNext()) {
            OrderItem orderItem = iterator.next();
            Long itemId = orderItem.getItem().getId();
            Integer newQuantity = requestedQuantities.get(itemId);

            if (newQuantity == null || !keptItemIds.add(itemId)) {
                iterator.remove();
            } else if (!newQuantity.equals(orderItem.getQuantity())) {
                orderItem.setQuantity(newQuantity);
            }
        }

        BigDecimal totalPrice = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> entry : requestedQuantities.entrySet()) {
            Item item = itemsById.get(entry.getKey());
            if (!keptItemIds.contains(entry.getKey())) {
                OrderItem orderItem = new OrderItem();
                orderItem.setOrder(order);
                orderItem.setItem(item);
                orderItem.setQuantity(entry.getValue());
                order.getOrderItems().add(orderItem);
            }
            totalPrice = totalPrice.add(item.getPrice().multiply(BigDecimal.valueOf(entry.getValue())));
        }
        order.setTotalPrice(totalPrice);
    }
}