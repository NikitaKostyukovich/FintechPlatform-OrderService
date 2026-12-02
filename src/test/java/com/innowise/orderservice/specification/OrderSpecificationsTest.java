package com.innowise.orderservice.specification;

import com.innowise.orderservice.entity.Order;
import com.innowise.orderservice.entity.Status;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderSpecificationsTest {

    @Mock
    private Root<Order> root;
    @Mock
    private CriteriaBuilder builder;
    @Mock
    private Path<Long> userId;
    @Mock
    private Path<Status> status;
    @Mock
    private Path<LocalDateTime> createdAt;
    @Mock
    private Predicate predicate;

    @Test
    void absentFiltersProduceNoPredicates() {
        assertNull(OrderSpecifications.hasUserId(null).toPredicate(root, null, builder));
        assertNull(OrderSpecifications.hasStatus(null).toPredicate(root, null, builder));
        assertNull(OrderSpecifications.createdAtFrom(null).toPredicate(root, null, builder));
        assertNull(OrderSpecifications.createdAtTo(null).toPredicate(root, null, builder));
        verifyNoInteractions(root, builder);
    }

    @Test
    void userAndStatusUseEquality() {
        when(root.<Long>get("userId")).thenReturn(userId);
        when(root.<Status>get("status")).thenReturn(status);
        when(builder.equal(userId, 10L)).thenReturn(predicate);
        when(builder.equal(status, Status.PAID)).thenReturn(predicate);

        assertSame(predicate, OrderSpecifications.hasUserId(10L).toPredicate(root, null, builder));
        assertSame(predicate, OrderSpecifications.hasStatus(Status.PAID).toPredicate(root, null, builder));
    }

    @Test
    void dateBoundsAreInclusive() {
        LocalDateTime from = LocalDateTime.of(2026, 1, 1, 0, 0);
        LocalDateTime to = from.plusDays(1);
        when(root.<LocalDateTime>get("createdAt")).thenReturn(createdAt);
        when(builder.greaterThanOrEqualTo(createdAt, from)).thenReturn(predicate);
        when(builder.lessThanOrEqualTo(createdAt, to)).thenReturn(predicate);

        assertSame(predicate, OrderSpecifications.createdAtFrom(from).toPredicate(root, null, builder));
        assertSame(predicate, OrderSpecifications.createdAtTo(to).toPredicate(root, null, builder));
    }
}
