package com.alcovia.tools.dto;

import com.alcovia.tools.error.ErrorCode;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * The error block of a failed tool response: {@code {"code":"forbidden","message":"..."}}.
 *
 * <p>{@code code} is always one of the four assignment error codes; {@code message} is free text
 * for the model to read.</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ToolError(ErrorCode code, String message) {
}
