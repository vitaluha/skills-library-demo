package dev.skillslibrary.orders.service;

import dev.skillslibrary.orders.error.DomainException;
import dev.skillslibrary.orders.error.ErrorCode;

public class OrderLimitExceededException extends DomainException {

    public OrderLimitExceededException(int requested, int limit) {
        super(ErrorCode.ORDER_LIMIT_EXCEEDED,
                "Quantity " + requested + " exceeds the limit of " + limit + " per order");
    }
}
