package com.innowise.orderservice.entity;

public enum Status {
    CREATED, PAID, SHIPPED;
    public boolean canTransitionTo(Status target) {
        if (target == null) {
            return false;
        }
        if (this == target) {
            return this != SHIPPED;
        }
        return switch (this) {
            case CREATED -> target == PAID;
            case PAID -> target == SHIPPED;
            case SHIPPED -> false;
        };
    }
}
