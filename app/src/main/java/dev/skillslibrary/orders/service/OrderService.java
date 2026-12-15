package dev.skillslibrary.orders.service;

import dev.skillslibrary.orders.api.dto.CreateOrderRequest;
import dev.skillslibrary.orders.api.dto.OrderResponse;
import dev.skillslibrary.orders.domain.Order;
import dev.skillslibrary.orders.domain.OrderRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    static final int MAX_QUANTITY_PER_ORDER = 100;

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final Clock clock;

    public OrderService(OrderRepository orderRepository, Clock clock) {
        this.orderRepository = orderRepository;
        this.clock = clock;
    }

    @Transactional
    public OrderResponse create(CreateOrderRequest request) {
        if (request.quantity() > MAX_QUANTITY_PER_ORDER) {
            throw new OrderLimitExceededException(request.quantity(), MAX_QUANTITY_PER_ORDER);
        }
        Order saved = orderRepository.save(new Order(
                request.customerId(),
                request.sku(),
                request.quantity(),
                request.unitPriceCents(),
                Instant.now(clock)));
        log.info("order.created orderId={} sku={} quantity={}", saved.getId(), saved.getSku(), saved.getQuantity());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> list() {
        List<OrderResponse> orders = orderRepository.findAll().stream()
                .map(OrderService::toResponse)
                .toList();
        log.debug("order.list count={}", orders.size());
        return orders;
    }

    @Transactional(readOnly = true)
    public OrderResponse get(Long id) {
        OrderResponse order = orderRepository.findById(id)
                .map(OrderService::toResponse)
                .orElseThrow(() -> new OrderNotFoundException(id));
        log.info("order.fetched orderId={}", id);
        return order;
    }

    private static OrderResponse toResponse(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getCustomerId(),
                order.getSku(),
                order.getQuantity(),
                order.getUnitPriceCents(),
                order.getUnitPriceCents() * order.getQuantity(),
                order.getCreatedAt());
    }
}
