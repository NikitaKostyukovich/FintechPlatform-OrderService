package com.innowise.orderservice.mapper;


import com.innowise.orderservice.dto.user.UserProfileDto;
import com.innowise.orderservice.dto.order.OrderResponseDto;
import com.innowise.orderservice.dto.orderItem.OrderItemResponseDto;
import com.innowise.orderservice.entity.Order;
import com.innowise.orderservice.entity.OrderItem;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface OrderMapper {

    @Mapping(target = "itemId", source = "item.id")
    @Mapping(target = "itemName", source = "item.name")
    @Mapping(target = "unitPrice", source = "item.price")
    OrderItemResponseDto toOrderItemResponse(OrderItem orderItem);

    List<OrderItemResponseDto> toOrderItemResponseList(List<OrderItem> orderItems);

    @Mapping(target = "items", source = "order.orderItems")
    @Mapping(target = "id", source = "order.id")
    @Mapping(target = "userId", source = "order.userId")
    @Mapping(target = "status", source = "order.status")
    @Mapping(target = "totalPrice", source = "order.totalPrice")
    @Mapping(target = "createdAt", source = "order.createdAt")
    @Mapping(target = "updatedAt", source = "order.updatedAt")
    OrderResponseDto toOrderResponse(
            Order order,
            UserProfileDto user,
            boolean userInfoUnavailable
    );
}