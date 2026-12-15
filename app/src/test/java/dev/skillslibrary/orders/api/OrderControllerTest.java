package dev.skillslibrary.orders.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

import dev.skillslibrary.orders.api.dto.CreateOrderRequest;
import dev.skillslibrary.orders.api.dto.OrderResponse;
import dev.skillslibrary.orders.service.OrderLimitExceededException;
import dev.skillslibrary.orders.service.OrderNotFoundException;
import dev.skillslibrary.orders.service.OrderService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(OrderController.class)
class OrderControllerTest {

    private static final Instant CREATED_AT = Instant.parse("2026-10-01T12:00:00Z");
    private static final String VALID_BODY = """
            {"customerId":"c-42","sku":"MUG-01","quantity":2,"unitPriceCents":1250}
            """;

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private OrderService orderService;

    @Test
    void shouldReturnCreatedOrderWhenRequestIsValid() {
        given(orderService.create(any(CreateOrderRequest.class)))
                .willReturn(new OrderResponse(7L, "c-42", "MUG-01", 2, 1250, 2500, CREATED_AT));

        var result = mvc.post().uri("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_BODY);

        assertThat(result).hasStatus(HttpStatus.CREATED);
        assertThat(result).bodyJson().extractingPath("$.id").asNumber().isEqualTo(7);
        assertThat(result).bodyJson().extractingPath("$.totalCents").asNumber().isEqualTo(2500);
    }

    @Test
    void shouldReturnValidationErrorWhenQuantityIsZero() {
        var result = mvc.post().uri("/api/orders")
                .header("X-Trace-Id", "trace-validation")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"customerId":"c-42","sku":"MUG-01","quantity":0,"unitPriceCents":1250}
                        """);

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
        assertThat(result).bodyJson().extractingPath("$.traceId").isEqualTo("trace-validation");
    }

    @Test
    void shouldReturnLimitErrorWhenQuantityExceedsLimit() {
        given(orderService.create(any(CreateOrderRequest.class)))
                .willThrow(new OrderLimitExceededException(500, 100));

        var result = mvc.post().uri("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"customerId":"c-42","sku":"MUG-01","quantity":500,"unitPriceCents":1250}
                        """);

        assertThat(result).hasStatus(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("ORDER_LIMIT_EXCEEDED");
    }

    @Test
    void shouldEchoTraceIdWhenHeaderIsPresent() {
        given(orderService.list()).willReturn(List.of());

        var result = mvc.get().uri("/api/orders").header("X-Trace-Id", "trace-123");

        assertThat(result).hasStatusOk();
        assertThat(result).hasHeader("X-Trace-Id", "trace-123");
    }

    @Test
    void shouldGenerateTraceIdWhenHeaderIsMissing() {
        given(orderService.list()).willReturn(List.of());

        var result = mvc.get().uri("/api/orders");

        assertThat(result).hasStatusOk();
        assertThat(result).headers().containsHeader("X-Trace-Id");
    }

    @Test
    void shouldListOrdersWhenOrdersExist() {
        given(orderService.list()).willReturn(List.of(
                new OrderResponse(1L, "c-1", "MUG-01", 1, 1250, 1250, CREATED_AT),
                new OrderResponse(2L, "c-2", "TEE-02", 3, 2000, 6000, CREATED_AT)));

        var result = mvc.get().uri("/api/orders");

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.length()").asNumber().isEqualTo(2);
        assertThat(result).bodyJson().extractingPath("$[1].sku").isEqualTo("TEE-02");
    }

    @Test
    void shouldReturnOrderWhenIdExists() {
        given(orderService.get(7L))
                .willReturn(new OrderResponse(7L, "c-42", "MUG-01", 2, 1250, 2500, CREATED_AT));

        var result = mvc.get().uri("/api/orders/7");

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.id").asNumber().isEqualTo(7);
        assertThat(result).bodyJson().extractingPath("$.customerId").isEqualTo("c-42");
        assertThat(result).bodyJson().extractingPath("$.totalCents").asNumber().isEqualTo(2500);
    }

    @Test
    void shouldReturnNotFoundErrorWhenIdIsUnknown() {
        given(orderService.get(42L)).willThrow(new OrderNotFoundException(42L));

        var result = mvc.get().uri("/api/orders/42").header("X-Trace-Id", "trace-404");

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("ORDER_NOT_FOUND");
        assertThat(result).bodyJson().extractingPath("$.message").isEqualTo("Order 42 was not found");
        assertThat(result).bodyJson().extractingPath("$.traceId").isEqualTo("trace-404");
    }
}
