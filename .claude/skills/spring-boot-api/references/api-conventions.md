# API conventions (reference)

Loaded when a step needs the detail. `SKILL.md` has the rules; this file has the shapes.

## Error body

Every non-2xx response has exactly these three fields:

```json
{ "code": "ORDER_NOT_FOUND", "message": "Order 42 was not found", "traceId": "3f1c2a90-..." }
```

- `code`: an `ErrorCode` constant name, UPPER_SNAKE_CASE. Clients switch on it.
- `message`: for humans. May change between releases.
- `traceId`: the request's trace ID, read from the MDC by `GlobalExceptionHandler`.

## Adding a new error

```java
// error/ErrorCode.java
SKU_DISCONTINUED(HttpStatus.UNPROCESSABLE_ENTITY),

// service/SkuDiscontinuedException.java
public class SkuDiscontinuedException extends DomainException {
    public SkuDiscontinuedException(String sku) {
        super(ErrorCode.SKU_DISCONTINUED, "SKU " + sku + " is discontinued");
    }
}
```

`GlobalExceptionHandler.handleDomain` already turns any `DomainException` into the right
status and body. You do not need a new `@ExceptionHandler`.

## Status codes in use

| Situation | Status | Code |
|---|---|---|
| Bean Validation failed, unreadable body | 400 | `VALIDATION_FAILED` |
| Resource not found | 404 | `<RESOURCE>_NOT_FOUND` |
| Business rule rejected the request | 422 | specific code, e.g. `ORDER_LIMIT_EXCEEDED` |
| Anything unexpected | 500 | `INTERNAL_ERROR` |

## Trace IDs

- Header: `X-Trace-Id`. MDC key: `traceId` (`TraceIdFilter.MDC_KEY`).
- Missing or blank header: the filter generates a UUID.
- The filter echoes the header on every response, success or error.

## Layering

```
api (controllers, api.dto records)  ->  service (logic, domain exceptions)  ->  domain (entities, repositories)
```

`ArchitectureTest` fails the build if `api` depends on `domain`, if anything outside
`service` uses a repository, if a DTO is not a record, or if an exception does not extend
`DomainException`.

## Logging

```java
log.info("order.created orderId={} sku={} quantity={}", saved.getId(), saved.getSku(), saved.getQuantity());
```

Every `{}` has a `key=` in front of it. No request bodies, no whole DTOs, no concatenation.
