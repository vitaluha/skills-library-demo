package dev.skillslibrary.orders.service;

import dev.skillslibrary.orders.error.DomainException;
import dev.skillslibrary.orders.error.ErrorCode;

public class OrderNotFoundException extends DomainException {

    public OrderNotFoundException(Long id) {
        super(ErrorCode.ORDER_NOT_FOUND, "Order " + id + " was not found");
    }
}
