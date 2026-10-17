package dev.skillslibrary.orders.api.dto;

import java.time.Instant;

public record OrderResponse(
        Long id,
        String customerId,
        String sku,
        int quantity,
        long unitPriceCents,
        long totalCents,
        Instant createdAt) {
}
