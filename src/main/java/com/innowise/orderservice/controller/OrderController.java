package com.innowise.orderservice.controller;

import com.innowise.orderservice.dto.order.OrderCreateRequestDto;
import com.innowise.orderservice.dto.order.OrderResponseDto;
import com.innowise.orderservice.dto.order.OrderUpdateRequestDto;
import com.innowise.orderservice.entity.Status;
import com.innowise.orderservice.security.OrderAccess;
import com.innowise.orderservice.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final OrderAccess orderAccess;

    public OrderController(OrderService orderService, OrderAccess orderAccess) {
        this.orderService = orderService;
        this.orderAccess = orderAccess;
    }

    @PostMapping
    @PreAuthorize("@orderAccess.isUserOrAdmin(authentication)")
    public ResponseEntity<OrderResponseDto> createOrder(
            @Valid @RequestBody OrderCreateRequestDto request,
            Authentication authentication
    ) {
        Long userId = orderAccess.currentUserId(authentication);
        OrderCreateRequestDto trusted = new OrderCreateRequestDto(userId, request.items());
        OrderResponseDto created = orderService.createOrder(trusted);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@orderAccess.isAdmin(authentication) or @orderAccess.isOwner(#id, authentication)")
    public ResponseEntity<OrderResponseDto> getOrderById(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrderById(id));
    }

    @GetMapping
    @PreAuthorize("@orderAccess.isUserOrAdmin(authentication)")
    public ResponseEntity<Page<OrderResponseDto>> getOrders(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Status status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            Pageable pageable,
            Authentication authentication
    ) {
        Long effectiveUserId = orderAccess.isAdmin(authentication)
                ? userId
                : orderAccess.currentUserId(authentication);

        // endDate включается целиком, до конца суток
        LocalDateTime createdFrom = startDate == null ? null : startDate.atStartOfDay();
        LocalDateTime createdTo = endDate == null ? null : endDate.atTime(LocalTime.MAX);

        return ResponseEntity.ok(orderService.getOrders(effectiveUserId, status, createdFrom, createdTo, pageable));
    }

    /** Только ADMIN. */
    @GetMapping("/user/{userId}")
    @PreAuthorize("@orderAccess.isAdmin(authentication)")
    public ResponseEntity<Page<OrderResponseDto>> getOrdersByUserId(
            @PathVariable Long userId,
            Pageable pageable
    ) {
        return ResponseEntity.ok(orderService.getOrdersByUserId(userId, pageable));
    }

    /** Только ADMIN. */
    @PutMapping("/{id}")
    @PreAuthorize("@orderAccess.isAdmin(authentication)")
    public ResponseEntity<OrderResponseDto> updateOrder(
            @PathVariable Long id,
            @Valid @RequestBody OrderUpdateRequestDto request
    ) {
        return ResponseEntity.ok(orderService.updateOrder(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@orderAccess.isAdmin(authentication) or @orderAccess.isOwner(#id, authentication)")
    public ResponseEntity<Void> deleteOrder(@PathVariable Long id) {
        orderService.deleteOrder(id);
        return ResponseEntity.noContent().build();
    }
}