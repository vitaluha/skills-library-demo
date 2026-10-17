package dev.skillslibrary.orders.error;

import dev.skillslibrary.orders.trace.TraceIdFilter;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(DomainException.class)
    ResponseEntity<ApiError> handleDomain(DomainException ex) {
        log.info("request.rejected code={}", ex.code());
        return body(ex.code(), ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
        String fields = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + " " + e.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining(", "));
        log.info("request.invalid fields={}", ex.getBindingResult().getFieldErrorCount());
        return body(ErrorCode.VALIDATION_FAILED, "Invalid request: " + fields);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiError> handleUnreadable(HttpMessageNotReadableException ex) {
        return body(ErrorCode.VALIDATION_FAILED, "Request body is missing or malformed");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> handleUnexpected(Exception ex) {
        log.error("request.failed exception={}", ex.getClass().getSimpleName(), ex);
        return body(ErrorCode.INTERNAL_ERROR, "Unexpected error");
    }

    private static ResponseEntity<ApiError> body(ErrorCode code, String message) {
        return ResponseEntity.status(code.status())
                .body(new ApiError(code.name(), message, MDC.get(TraceIdFilter.MDC_KEY)));
    }
}
