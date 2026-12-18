package com.alcovia.tools.error;

import com.alcovia.tools.dto.ToolResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Turns a {@link ToolException} into the standard response envelope with a matching status.
 *
 * <p>Only this one exception type is handled here on purpose. A blanket {@code Exception}
 * handler in a {@code @RestControllerAdvice} would also catch the framework's own 404 and 405
 * responses and relabel them, which would be worse than letting the framework answer them.</p>
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(ToolException.class)
    public ResponseEntity<ToolResponse<Void>> handleToolException(ToolException exception) {
        return ResponseEntity
                .status(statusFor(exception.code()))
                .body(ToolResponse.failure(exception));
    }

    private static HttpStatus statusFor(ErrorCode code) {
        return switch (code) {
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case INVALID_REQUEST, NEEDS_CLARIFICATION -> HttpStatus.BAD_REQUEST;
        };
    }
}
