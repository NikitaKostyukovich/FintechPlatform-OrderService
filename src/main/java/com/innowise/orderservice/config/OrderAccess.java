package com.innowise.orderservice.security;

import com.innowise.orderservice.repository.OrderRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component("orderAccess")
public class OrderAccess {

    private static final String ROLE_ADMIN = "ADMIN";
    private static final String ROLE_USER = "USER";

    private final OrderRepository orderRepository;

    public OrderAccess(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    public boolean isAdmin(Authentication authentication) {
        return ROLE_ADMIN.equals(role(authentication));
    }

    public boolean isUserOrAdmin(Authentication authentication) {
        String role = role(authentication);
        return ROLE_USER.equals(role) || ROLE_ADMIN.equals(role);
    }

    public Long currentUserId(Authentication authentication) {
        Object raw = jwt(authentication).getClaim("user_id");
        if (raw instanceof Number number) {
            return number.longValue();
        }
        throw new AccessDeniedException("Token has no user_id");
    }

    public boolean isOwner(Long orderId, Authentication authentication) {
        Long userId = currentUserId(authentication);
        return orderRepository.findById(orderId)
                .map(order -> userId.equals(order.getUserId()))
                .orElse(false);
    }

    private String role(Authentication authentication) {
        return jwt(authentication).getClaimAsString("role");
    }

    private Jwt jwt(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return jwt;
        }
        throw new AccessDeniedException("JWT authentication is required");
    }
}