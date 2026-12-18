package com.alcovia.tools.error;

import java.util.Objects;

/**
 * A tool-level failure carrying one of the four assignment error codes.
 *
 * <p>Services throw this instead of returning ad-hoc errors, so every failure path produces the
 * same {@code {"ok":false,"error":{"code":...,"message":...}}} shape and the same HTTP status.</p>
 */
public class ToolException extends RuntimeException {

    private final ErrorCode code;

    private ToolException(ErrorCode code, String message) {
        super(message);
        this.code = Objects.requireNonNull(code, "code");
    }

    public ErrorCode code() {
        return code;
    }

    public static ToolException forbidden(String message) {
        return new ToolException(ErrorCode.FORBIDDEN, message);
    }

    public static ToolException notFound(String message) {
        return new ToolException(ErrorCode.NOT_FOUND, message);
    }

    public static ToolException invalidRequest(String message) {
        return new ToolException(ErrorCode.INVALID_REQUEST, message);
    }

    public static ToolException needsClarification(String message) {
        return new ToolException(ErrorCode.NEEDS_CLARIFICATION, message);
    }
}
