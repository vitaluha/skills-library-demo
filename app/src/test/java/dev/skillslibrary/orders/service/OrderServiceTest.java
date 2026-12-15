package dev.skillslibrary.orders.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.skillslibrary.orders.api.dto.CreateOrderRequest;
import dev.skillslibrary.orders.domain.Order;
import dev.skillslibrary.orders.domain.OrderRepository;
import dev.skillslibrary.orders.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class OrderServiceTest {

    private final OrderRepository repository = mock(OrderRepository.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-10-01T12:00:00Z"), ZoneOffset.UTC);
    private final OrderService service = new OrderService(repository, clock);

    @Test
    void shouldComputeTotalWhenOrderIsCreated() {
        given(repository.save(any(Order.class))).willAnswer(call -> call.getArgument(0));

        var response = service.create(new CreateOrderRequest("c-42", "MUG-01", 3, 1250));

        assertThat(response.totalCents()).isEqualTo(3750);
        assertThat(response.createdAt()).isEqualTo(Instant.parse("2026-10-01T12:00:00Z"));
    }

    @Test
    void shouldRejectOrderWhenQuantityExceedsLimit() {
        assertThatThrownBy(() -> service.create(new CreateOrderRequest("c-42", "MUG-01", 101, 1250)))
                .isInstanceOf(OrderLimitExceededException.class)
                .extracting(e -> ((OrderLimitExceededException) e).code())
                .isEqualTo(ErrorCode.ORDER_LIMIT_EXCEEDED);
        verify(repository, never()).save(any());
    }

    @Test
    void shouldReturnOrderWhenIdExists() {
        var order = new Order("c-42", "MUG-01", 3, 1250, Instant.parse("2026-10-01T12:00:00Z"));
        given(repository.findById(7L)).willReturn(Optional.of(order));

        var response = service.get(7L);

        assertThat(response.customerId()).isEqualTo("c-42");
        assertThat(response.sku()).isEqualTo("MUG-01");
        assertThat(response.totalCents()).isEqualTo(3750);
    }

    @Test
    void shouldThrowNotFoundWhenIdIsUnknown() {
        given(repository.findById(42L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(42L))
                .isInstanceOf(OrderNotFoundException.class)
                .extracting(e -> ((OrderNotFoundException) e).code())
                .isEqualTo(ErrorCode.ORDER_NOT_FOUND);
    }
}
