---
name: spring-boot-api
description: Add or change REST endpoints in the Orders API (Spring Boot, package dev.skillslibrary.orders) the way this team reviews them - ApiError error bodies with codes, X-Trace-Id handling, thin controllers over services, record DTOs, should<Outcome>When<Condition> tests with AssertJ. Use when adding an endpoint, an error case, or controller tests in this repo. Not for build, dependency, or database-schema work.
---

# Orders API endpoints

## Workflow

1. Read the controller, service and `GlobalExceptionHandler` you will touch. Copy their shape.
2. Put the behaviour in the service. The controller calls one service method and returns its DTO.
3. For every new failure case: add an `ErrorCode` constant (it holds the HTTP status), then a
   `DomainException` subclass next to the service that throws it. Let `GlobalExceptionHandler` map it.
4. Write a `@WebMvcTest` test for each status the endpoint can return, success and error,
   asserting `code` and `traceId` in error bodies. Details: [references/testing.md](references/testing.md).
5. Run `./mvnw -q test`. It includes `ArchitectureTest`, which enforces the layering rules.

## Hard rules (MUST: a reviewer blocks the PR)

- Errors MUST be `ApiError` (`code`, `message`, `traceId`) from the one `@RestControllerAdvice`.
  Never `ProblemDetail`, `ResponseStatusException`, `ResponseEntity.notFound()`, or a map.
- Controllers MUST NOT read or set `X-Trace-Id`. `TraceIdFilter` owns it.
- Controllers MUST NOT import from `..domain..`. Entities never leave the service.
- DTOs MUST be records. Request DTOs use Bean Validation; the parameter is `@Valid`.
- Code MUST NOT log a request body or DTO.

Full contract with examples: [references/api-conventions.md](references/api-conventions.md).

## Preferences (SHOULD: a reviewer comments, then approves)

- Log lines as `event.name key={}`: `order.fetched orderId={}`.
- Error messages name the thing and the ID: `Order 42 was not found`.
- One test per behaviour; no shared mutable fixtures.

## Non-goals

- Don't change `TraceIdFilter`, `ApiError` or the advice's existing handlers unless the task says so.
- Don't add dependencies, Spring profiles, or security config.
- Don't switch to `@SpringBootTest` to make a controller test pass.
