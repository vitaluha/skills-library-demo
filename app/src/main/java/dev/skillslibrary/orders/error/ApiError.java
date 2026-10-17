package dev.skillslibrary.orders.error;

/** The only error body this API returns. */
public record ApiError(String code, String message, String traceId) {
}
