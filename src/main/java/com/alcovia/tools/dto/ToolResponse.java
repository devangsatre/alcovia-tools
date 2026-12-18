package com.alcovia.tools.dto;

import com.alcovia.tools.error.ErrorCode;
import com.alcovia.tools.error.ToolException;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * The envelope every tool response uses.
 *
 * <ul>
 *   <li>success: {@code {"ok":true,"data":{...}}}</li>
 *   <li>tool failure: {@code {"ok":false,"error":{"code":"forbidden","message":"..."}}}</li>
 * </ul>
 *
 * <p>Only one of {@code data} and {@code error} is ever present, which is what the
 * {@code NON_NULL} inclusion guarantees.</p>
 *
 * @param <T> the payload type of the tool
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ToolResponse<T>(boolean ok, T data, ToolError error) {

    /** A successful tool call. */
    public static <T> ToolResponse<T> success(T data) {
        return new ToolResponse<>(true, data, null);
    }

    /** A failed tool call with one of the four assignment error codes. */
    public static <T> ToolResponse<T> failure(ErrorCode code, String message) {
        return new ToolResponse<>(false, null, new ToolError(code, message));
    }

    /** A failed tool call from a {@link ToolException}. */
    public static <T> ToolResponse<T> failure(ToolException exception) {
        return failure(exception.code(), exception.getMessage());
    }
}
