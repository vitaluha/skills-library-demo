# Orders API team conventions

These are the rules a reviewer on this (fictional) team checks in every pull
request. Several are deliberately not Spring Boot defaults: that is the point.
A generic answer can compile, pass its tests, and still break these.

Each rule has an ID. `scripts/check-conventions.sh` reports on them by ID.

## Error contract (`error_contract`)

- Every error response has exactly this body, and nothing else:

  ```json
  { "code": "ORDER_NOT_FOUND", "message": "Order 42 was not found", "traceId": "3f1c…" }
  ```

- The body is the `ApiError` record (`dev.skillslibrary.orders.error.ApiError`).
- One `@RestControllerAdvice` builds it: `GlobalExceptionHandler`. No second advice,
  no per-controller `@ExceptionHandler`.
- Never Spring's default error body (`timestamp`, `status`, `error`, `path`).
  Never `ProblemDetail`. Never `ResponseStatusException`. Never
  `ResponseEntity.notFound()` or a hand-built error map in a controller.
- `code` is UPPER_SNAKE_CASE and comes from the `ErrorCode` enum, which also
  holds the HTTP status. Adding an error means adding an `ErrorCode` constant.

## Trace IDs (`trace_id`)

- Read `X-Trace-Id` from the request. If it is missing or blank, generate a UUID.
- Put it in the MDC under `traceId` for the whole request.
- Echo it in the `X-Trace-Id` response header, on success and on error.
- Put it in every error body's `traceId`.
- `TraceIdFilter` already does this. New endpoints get it for free; don't
  re-implement it in a controller.

## Layering (`layering`)

- Controllers (`..api..`) are thin: validate, call one service method, return.
- Controllers never touch repositories.
- Entities (`..domain..`) never leave the service layer. Services return DTOs.
- DTOs (`..api.dto..`) are Java records. Request DTOs carry Bean Validation
  annotations and the controller parameter is `@Valid`.

## Exceptions (`exceptions`)

- Every exception the application throws on purpose extends `DomainException`
  and carries an `ErrorCode`.
- Domain exceptions live next to the service that throws them.

## Logging (`logging`)

- SLF4J only.
- Parameterized messages in `event.name key={} key={}` form. No string
  concatenation, no `{}` without a `key=` in front of it.
- Never log a request body or a whole DTO. Log IDs and counts.

## Tests (`test_naming`, `test_style`)

- Controller tests are `@WebMvcTest` slices with a `@MockitoBean` service.
  No `@SpringBootTest` for controller behaviour.
- Test method names: `should<Outcome>When<Condition>`, for example
  `shouldReturnNotFoundWhenOrderDoesNotExist`.
- Assertions are AssertJ (`assertThat`), including MVC assertions through
  `MockMvcTester`. No JUnit `Assertions.*`, no Hamcrest matchers.
