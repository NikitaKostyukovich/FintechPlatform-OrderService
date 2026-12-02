package com.innowise.orderservice.controller;

import com.innowise.orderservice.config.SecurityConfig;
import com.innowise.orderservice.dto.order.OrderCreateRequestDto;
import com.innowise.orderservice.dto.order.OrderUpdateRequestDto;
import com.innowise.orderservice.entity.Status;
import com.innowise.orderservice.exception.OrderNotFoundException;
import com.innowise.orderservice.exception.ResourceNotFoundException;
import com.innowise.orderservice.security.OrderAccess;
import com.innowise.orderservice.service.OrderService;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.UUID;
import java.util.stream.Stream;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import com.innowise.orderservice.exception.GlobalExceptionHandler;
import com.innowise.orderservice.exception.InvalidOrderStateException;
import com.innowise.orderservice.security.RestSecurityErrorHandler;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrderController.class)
@ContextConfiguration(classes = {OrderController.class, GlobalExceptionHandler.class,
        SecurityConfig.class, RestSecurityErrorHandler.class})
class OrderControllerTest {

    private static final String BASE_URL = "/api/orders";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    @MockitoBean(name = "orderAccess")
    private OrderAccess orderAccess;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private RequestPostProcessor userJwt() {
        return jwt()
                .jwt(jwt -> jwt.subject("10")
                        .claim("role", "USER"))
                .authorities(
                        new SimpleGrantedAuthority("ROLE_USER")
                );
    }

    private RequestPostProcessor adminJwt() {
        return jwt()
                .jwt(jwt -> jwt.subject("1")
                        .claim("role", "ADMIN"))
                .authorities(
                        new SimpleGrantedAuthority("ROLE_ADMIN")
                );
    }

    private void allowUser() {
        when(orderAccess.isUserOrAdmin(any(Authentication.class)))
                .thenReturn(true);

        when(orderAccess.currentUserId(any(Authentication.class)))
                .thenReturn(10L);
    }

    private void allowAdmin() {
        when(orderAccess.isAdmin(any(Authentication.class)))
                .thenReturn(true);
    }

    @Test
    void unauthenticatedRequestReturnsJsonError() throws Exception {
        mockMvc.perform(get(BASE_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401));
        verifyNoInteractions(orderService);
    }

    @Test
    void invalidOrderUpdateReturnsConflict() throws Exception {
        allowAdmin();
        when(orderService.updateOrder(eq(5L), any()))
                .thenThrow(new InvalidOrderStateException("Invalid status transition"));

        mockMvc.perform(put(BASE_URL + "/5").with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"status":"PAID","items":[{"itemId":1,"quantity":2}]}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Invalid status transition"));
    }

    @ParameterizedTest
    @MethodSource("orderReadErrors")
    void orderReadReturnsExpectedErrorResponse(RuntimeException failure, int expectedStatus) throws Exception {
        allowAdmin();
        when(orderService.getOrderById(5L)).thenThrow(failure);

        mockMvc.perform(get(BASE_URL + "/5").with(adminJwt()))
                .andExpect(status().is(expectedStatus))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.message").value(failure.getMessage()));
    }

    static Stream<Arguments> orderReadErrors() {
        return Stream.of(
                Arguments.of(new OrderNotFoundException(
                        UUID.fromString("00000000-0000-0000-0000-000000000005")), 404),
                Arguments.of(new IllegalArgumentException("Invalid order filter"), 400),
                Arguments.of(new IllegalStateException("Order state changed"), 409));
    }

    @Test
    void unexpectedFailureReturnsGenericError() throws Exception {
        allowAdmin();
        when(orderService.getOrderById(5L)).thenThrow(new RuntimeException("internal details"));

        mockMvc.perform(get(BASE_URL + "/5").with(adminJwt()))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("An unexpected internal error occurred"));
    }

    @Nested
    class CreateOrderTests {

        @Test
        void createOrder_shouldReturn201() throws Exception {
            allowUser();

            mockMvc.perform(post(BASE_URL)
                            .with(userJwt())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "userId": 10,
                                        "items": [
                                            {
                                                "itemId": 1,
                                                "quantity": 2
                                            }
                                        ]
                                    }
                                    """))
                    .andExpect(status().isCreated());

            verify(orderService)
                    .createOrder(any(OrderCreateRequestDto.class));
        }

        @Test
        void createOrder_shouldUseUserIdFromAuthentication()
                throws Exception {

            allowUser();

            mockMvc.perform(post(BASE_URL)
                            .with(userJwt())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "userId": 999,
                                        "items": [
                                            {
                                                "itemId": 1,
                                                "quantity": 2
                                            }
                                        ]
                                    }
                                    """))
                    .andExpect(status().isCreated());

            ArgumentCaptor<OrderCreateRequestDto> captor =
                    ArgumentCaptor.forClass(
                            OrderCreateRequestDto.class
                    );

            verify(orderService).createOrder(captor.capture());

            OrderCreateRequestDto request = captor.getValue();

            assertEquals(10L, request.userId());
            assertEquals(1, request.items().size());
            assertEquals(1L, request.items().getFirst().itemId());
            assertEquals(2, request.items().getFirst().quantity());
        }

        @Test
        void createOrder_shouldReturn400WhenItemsEmpty()
                throws Exception {

            mockMvc.perform(post(BASE_URL)
                            .with(userJwt())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "userId": 10,
                                        "items": []
                                    }
                                    """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(orderService);
        }

        @Test
        void createOrder_shouldReturn400WhenQuantityInvalid()
                throws Exception {

            mockMvc.perform(post(BASE_URL)
                            .with(userJwt())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "userId": 10,
                                        "items": [
                                            {
                                                "itemId": 1,
                                                "quantity": 0
                                            }
                                        ]
                                    }
                                    """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(orderService);
        }

        @Test
        void createOrder_shouldReturn400WhenJsonMalformed()
                throws Exception {

            mockMvc.perform(post(BASE_URL)
                            .with(userJwt())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{ invalid json }"))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(orderService);
        }
    }

    @Nested
    class GetOrderTests {

        @Test
        void getOrderById_shouldReturn200ForAdmin()
                throws Exception {

            allowAdmin();

            mockMvc.perform(get(BASE_URL + "/1")
                            .with(adminJwt()))
                    .andExpect(status().isOk());

            verify(orderService).getOrderById(1L);
        }

        @Test
        void getOrderById_shouldReturn200ForOwner()
                throws Exception {

            when(orderAccess.isOwner(
                    eq(1L),
                    any(Authentication.class)
            )).thenReturn(true);

            mockMvc.perform(get(BASE_URL + "/1")
                            .with(userJwt()))
                    .andExpect(status().isOk());

            verify(orderService).getOrderById(1L);
        }

        @Test
        void getOrderById_shouldReturn403ForNonOwner()
                throws Exception {

            mockMvc.perform(get(BASE_URL + "/1")
                            .with(userJwt()))
                    .andExpect(status().isForbidden());

            verifyNoInteractions(orderService);
        }

        @Test
        void getOrderById_shouldReturn404WhenOrderNotFound()
                throws Exception {

            allowAdmin();

            when(orderService.getOrderById(404L))
                    .thenThrow(new ResourceNotFoundException(
                            "Order not found with id: 404"
                    ));

            mockMvc.perform(get(BASE_URL + "/404")
                            .with(adminJwt()))
                    .andExpect(status().isNotFound());

            verify(orderService).getOrderById(404L);
        }
    }

    @Nested
    class GetOrdersTests {

        @Test
        void getOrders_shouldReturnPageForAdmin()
                throws Exception {

            allowAdmin();

            when(orderAccess.isUserOrAdmin(
                    any(Authentication.class)
            )).thenReturn(true);

            when(orderService.getOrders(
                    isNull(),
                    isNull(),
                    isNull(),
                    isNull(),
                    any(Pageable.class)
            )).thenReturn(Page.empty());

            mockMvc.perform(get(BASE_URL)
                            .with(adminJwt()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").isArray())
                    .andExpect(jsonPath("$.content").isEmpty());

            verify(orderService).getOrders(
                    isNull(),
                    isNull(),
                    isNull(),
                    isNull(),
                    any(Pageable.class)
            );
        }

        @Test
        void getOrders_shouldUseAuthenticatedUserId()
                throws Exception {

            allowUser();

            when(orderService.getOrders(
                    eq(10L),
                    isNull(),
                    isNull(),
                    isNull(),
                    any(Pageable.class)
            )).thenReturn(Page.empty());

            mockMvc.perform(get(BASE_URL)
                            .with(userJwt())
                            .param("userId", "999"))
                    .andExpect(status().isOk());

            verify(orderService).getOrders(
                    eq(10L),
                    isNull(),
                    isNull(),
                    isNull(),
                    any(Pageable.class)
            );
        }

        @Test
        void getOrders_shouldApplyFiltersAndPagination()
                throws Exception {

            allowAdmin();

            when(orderAccess.isUserOrAdmin(
                    any(Authentication.class)
            )).thenReturn(true);

            when(orderService.getOrders(
                    eq(20L),
                    eq(Status.PAID),
                    any(),
                    any(),
                    any(Pageable.class)
            )).thenReturn(Page.empty());

            mockMvc.perform(get(BASE_URL)
                            .with(adminJwt())
                            .param("userId", "20")
                            .param("status", "PAID")
                            .param("startDate", "2025-01-01")
                            .param("endDate", "2025-12-31")
                            .param("page", "1")
                            .param("size", "5"))
                    .andExpect(status().isOk());

            ArgumentCaptor<Pageable> pageableCaptor =
                    ArgumentCaptor.forClass(Pageable.class);

            verify(orderService).getOrders(
                    eq(20L),
                    eq(Status.PAID),
                    eq(LocalDate.of(2025, 1, 1)
                            .atStartOfDay()),
                    eq(LocalDate.of(2025, 12, 31)
                            .atTime(LocalTime.MAX)),
                    pageableCaptor.capture()
            );

            Pageable pageable = pageableCaptor.getValue();

            assertEquals(1, pageable.getPageNumber());
            assertEquals(5, pageable.getPageSize());
        }

        @Test
        void getOrders_shouldReturn400WhenStatusInvalid()
                throws Exception {

            mockMvc.perform(get(BASE_URL)
                            .with(adminJwt())
                            .param("status", "INVALID"))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(orderService);
        }

        @Test
        void getOrders_shouldReturn400WhenDateInvalid()
                throws Exception {

            mockMvc.perform(get(BASE_URL)
                            .with(adminJwt())
                            .param("startDate", "invalid-date"))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(orderService);
        }
    }

    @Nested
    class GetOrdersByUserIdTests {

        @Test
        void getOrdersByUserId_shouldReturn200ForAdmin()
                throws Exception {

            allowAdmin();

            when(orderService.getOrdersByUserId(
                    eq(10L),
                    any(Pageable.class)
            )).thenReturn(Page.empty());

            mockMvc.perform(get(BASE_URL + "/user/10")
                            .with(adminJwt()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").isArray());

            verify(orderService).getOrdersByUserId(
                    eq(10L),
                    any(Pageable.class)
            );
        }

        @Test
        void getOrdersByUserId_shouldReturn403ForUser()
                throws Exception {

            mockMvc.perform(get(BASE_URL + "/user/10")
                            .with(userJwt()))
                    .andExpect(status().isForbidden());

            verifyNoInteractions(orderService);
        }
    }

    @Nested
    class UpdateOrderTests {

        @Test
        void updateOrder_shouldReturn200ForAdmin()
                throws Exception {

            allowAdmin();

            mockMvc.perform(put(BASE_URL + "/1")
                            .with(adminJwt())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "status": "PAID","items":[{"itemId":1,"quantity":2}]
                                    }
                                    """))
                    .andExpect(status().isOk());

            ArgumentCaptor<OrderUpdateRequestDto> captor =
                    ArgumentCaptor.forClass(
                            OrderUpdateRequestDto.class
                    );

            verify(orderService)
                    .updateOrder(eq(1L), captor.capture());

            assertEquals(Status.PAID, captor.getValue().status());
            assertEquals(2, captor.getValue().items().getFirst().quantity());
        }

        @Test
        void updateOrder_shouldReturn403ForUser()
                throws Exception {

            mockMvc.perform(put(BASE_URL + "/1")
                            .with(userJwt())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "status": "PAID","items":[{"itemId":1,"quantity":2}]
                                    }
                                    """))
                    .andExpect(status().isForbidden());

            verifyNoInteractions(orderService);
        }

        @Test
        void updateOrder_shouldReturn404WhenOrderNotFound()
                throws Exception {

            allowAdmin();

            when(orderService.updateOrder(
                    eq(404L),
                    any(OrderUpdateRequestDto.class)
            )).thenThrow(new ResourceNotFoundException(
                    "Order not found with id: 404"
            ));

            mockMvc.perform(put(BASE_URL + "/404")
                            .with(adminJwt())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "status": "PAID","items":[{"itemId":1,"quantity":2}]
                                    }
                                    """))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    class DeleteOrderTests {

        @Test
        void deleteOrder_shouldReturn204ForAdmin()
                throws Exception {

            allowAdmin();

            mockMvc.perform(delete(BASE_URL + "/1")
                            .with(adminJwt())
                            .with(csrf()))
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));

            verify(orderService).deleteOrder(1L);
        }

        @Test
        void deleteOrder_shouldReturn204ForOwner()
                throws Exception {

            when(orderAccess.isOwner(
                    eq(1L),
                    any(Authentication.class)
            )).thenReturn(true);

            mockMvc.perform(delete(BASE_URL + "/1")
                            .with(userJwt())
                            .with(csrf()))
                    .andExpect(status().isNoContent());

            verify(orderService).deleteOrder(1L);
        }

        @Test
        void deleteOrder_shouldReturn403ForNonOwner()
                throws Exception {

            mockMvc.perform(delete(BASE_URL + "/1")
                            .with(userJwt())
                            .with(csrf()))
                    .andExpect(status().isForbidden());

            verifyNoInteractions(orderService);
        }

        @Test
        void deleteOrder_shouldReturn404WhenOrderNotFound()
                throws Exception {

            allowAdmin();

            doThrow(new ResourceNotFoundException(
                    "Order not found with id: 404"
            )).when(orderService).deleteOrder(404L);

            mockMvc.perform(delete(BASE_URL + "/404")
                            .with(adminJwt())
                            .with(csrf()))
                    .andExpect(status().isNotFound());
        }
    }
}