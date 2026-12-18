package com.alcovia.tools.dto;

import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.Role;
import tools.jackson.databind.JsonNode;

import java.util.Optional;

/**
 * The envelope a tool call arrives in, matching the shape in {@code sample_calls.json}:
 * {@code {"caller_id":"P001","role":"parent","args":{...}}}.
 *
 * <p>{@code role} stays a string here and is converted through {@link Role#fromValue(String)}
 * rather than by Jackson. An unknown role must become a tool error with one of the four
 * assignment codes, not a deserialisation failure that bypasses the error contract.</p>
 *
 * <p>{@code args} stays a JSON tree so each tool can bind it to its own typed argument record
 * and report a bad argument as {@code invalid_request}.</p>
 */
public record ToolRequest(String callerId, String role, JsonNode args) {

    /** The caller, or empty when the role or the caller id is missing or unknown. */
    public Optional<Caller> resolveCaller() {
        Role parsedRole = Role.fromValue(role);
        if (parsedRole == null || callerId == null || callerId.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new Caller(callerId, parsedRole));
    }
}
