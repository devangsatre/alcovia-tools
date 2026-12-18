package com.alcovia.tools.error;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * The only error codes a tool is allowed to return.
 *
 * <p>These four values come from the assignment. There are deliberately no other codes: a
 * tool-level failure is always one of these, and anything else is a programming fault, not an
 * outcome a caller should reason about.</p>
 */
public enum ErrorCode {
    FORBIDDEN("forbidden"),
    NOT_FOUND("not_found"),
    INVALID_REQUEST("invalid_request"),
    NEEDS_CLARIFICATION("needs_clarification");

    private final String value;

    ErrorCode(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }
}
