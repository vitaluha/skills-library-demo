package dev.skillslibrary.orders.error;

import org.springframework.http.HttpStatus;

/** Every error code the API can return. The code is the contract; the message is for humans. */
public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST),
    ORDER_LIMIT_EXCEEDED(HttpStatus.UNPROCESSABLE_ENTITY),
    ORDER_NOT_FOUND(HttpStatus.NOT_FOUND),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR);

    private final HttpStatus status;

    ErrorCode(HttpStatus status) {
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
