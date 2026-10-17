# Testing conventions (reference)

## Controller tests

`@WebMvcTest(<Controller>.class)` with the service as a `@MockitoBean`. The slice includes
`GlobalExceptionHandler` and `TraceIdFilter`, so error bodies and trace headers are real.

```java
@WebMvcTest(OrderController.class)
class OrderControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private OrderService orderService;

    @Test
    void shouldReturnLimitErrorWhenQuantityExceedsLimit() {
        given(orderService.create(any(CreateOrderRequest.class)))
                .willThrow(new OrderLimitExceededException(500, 100));

        var result = mvc.post().uri("/api/orders")
                .header("X-Trace-Id", "trace-422")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"customerId":"c-42","sku":"MUG-01","quantity":500,"unitPriceCents":1250}
                        """);

        assertThat(result).hasStatus(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("ORDER_LIMIT_EXCEEDED");
        assertThat(result).bodyJson().extractingPath("$.traceId").isEqualTo("trace-422");
        assertThat(result).hasHeader("X-Trace-Id", "trace-422");
    }
}
```

## Naming

`should<Outcome>When<Condition>`, both parts in UpperCamelCase:

- `shouldReturnCreatedOrderWhenRequestIsValid`
- `shouldReturnValidationErrorWhenQuantityIsZero`
- not `createOrder_returns400`, not `testCreate`, not `returnsValidationError`

## Assertions

AssertJ only: `assertThat`, `assertThatThrownBy`, and `MockMvcTester`'s assertions.
No `org.junit.jupiter.api.Assertions`, no Hamcrest (`is(...)`, `jsonPath(..., is(...))`).

## Service tests

Plain JUnit with Mockito mocks and a fixed `Clock`. No Spring context.
