package com.innowise.orderservice.security;

import com.innowise.orderservice.entity.Order;
import com.innowise.orderservice.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderAccessTest {

    private final OrderRepository repository = mock(OrderRepository.class);
    private final OrderAccess access = new OrderAccess(repository);

    @ParameterizedTest
    @CsvSource({"ADMIN,true,true", "USER,false,true", "AUDITOR,false,false"})
    void recognizesAllowedRoles(String role, boolean admin, boolean userOrAdmin) {
        JwtAuthenticationToken authentication = authentication(role);
        assertEquals(admin, access.isAdmin(authentication));
        assertEquals(userOrAdmin, access.isUserOrAdmin(authentication));
        assertEquals(10L, access.currentUserId(authentication));
    }

    @Test
    void checksOwnershipAndHandlesMissingOrders() {
        Order ownOrder = new Order();
        ownOrder.setUserId(10L);
        Order otherOrder = new Order();
        otherOrder.setUserId(20L);
        when(repository.findById(1L)).thenReturn(Optional.of(ownOrder));
        when(repository.findById(2L)).thenReturn(Optional.of(otherOrder));
        when(repository.findById(3L)).thenReturn(Optional.empty());

        JwtAuthenticationToken authentication = authentication("USER");
        assertTrue(access.isOwner(1L, authentication));
        assertFalse(access.isOwner(2L, authentication));
        assertFalse(access.isOwner(3L, authentication));
    }

    @Test
    void rejectsMissingUserIdAndNonJwtAuthentication() {
        Jwt jwt = Jwt.withTokenValue("test").header("alg", "none").claim("role", "USER").build();
        assertThrows(AccessDeniedException.class, () -> access.isOwner(1L, new JwtAuthenticationToken(jwt)));
        assertThrows(AccessDeniedException.class,
                () -> access.currentUserId(new TestingAuthenticationToken("user", "password")));
        assertThrows(AccessDeniedException.class, () -> access.currentUserId(null));
        verifyNoInteractions(repository);
    }

    private JwtAuthenticationToken authentication(String role) {
        return new JwtAuthenticationToken(Jwt.withTokenValue("test").header("alg", "none")
                .claim("role", role).claim("user_id", 10).build());
    }
}
