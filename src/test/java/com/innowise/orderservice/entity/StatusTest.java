package com.innowise.orderservice.entity;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StatusTest {

    @ParameterizedTest
    @CsvSource(value = {
            "CREATED, CREATED, true",
            "CREATED, PAID, true",
            "CREATED, SHIPPED, false",
            "CREATED, NULL, false",
            "PAID, CREATED, false",
            "PAID, PAID, true",
            "PAID, SHIPPED, true",
            "SHIPPED, CREATED, false",
            "SHIPPED, PAID, false",
            "SHIPPED, SHIPPED, false"
    }, nullValues = "NULL")
    void validatesTransition(Status current, Status target, boolean allowed) {
        assertEquals(allowed, current.canTransitionTo(target));
    }
}
