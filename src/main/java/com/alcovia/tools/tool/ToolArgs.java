package com.alcovia.tools.tool;

import com.alcovia.tools.error.ToolException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;
import java.util.Set;

/**
 * Typed, validated access to the {@code args} object of a tool request.
 *
 * <p>The request envelope keeps {@code args} as a JSON tree so each tool can bind it to its own
 * record; this helper turns that tree into a plain string map and enforces the argument rules
 * that every tool shares: a required argument must be a non-blank string, an optional argument
 * is either absent or a string, and anything else is an {@code invalid_request}.</p>
 */
public final class ToolArgs {

    private static final ToolArgs EMPTY = new ToolArgs(Map.of());

    private final Map<String, Object> values;

    private ToolArgs(Map<String, Object> values) {
        this.values = values;
    }

    /** Reads the {@code args} tree, treating a missing or null tree as an empty argument list. */
    public static ToolArgs read(JsonMapper jsonMapper, JsonNode node) {
        if (node == null || node.isNull()) {
            return EMPTY;
        }
        if (!node.isObject()) {
            throw ToolException.invalidRequest("args must be a JSON object");
        }
        Map<String, Object> values;
        try {
            values = jsonMapper.convertValue(node, new TypeReference<Map<String, Object>>() {
            });
        } catch (RuntimeException ex) {
            throw ToolException.invalidRequest("args must be a JSON object");
        }
        return values == null || values.isEmpty() ? EMPTY : new ToolArgs(values);
    }

    /** A required, non-blank string argument. */
    public String requireString(String name) {
        String value = optionalString(name);
        if (value == null || value.isBlank()) {
            throw ToolException.invalidRequest("Missing required argument '" + name + "'");
        }
        return value.trim();
    }

    /** An optional string argument; absent or JSON null returns {@code null}. */
    public String optionalString(String name) {
        Object raw = values.get(name);
        if (raw == null) {
            return null;
        }
        if (raw instanceof String text) {
            return text;
        }
        throw ToolException.invalidRequest("Argument '" + name + "' must be a string");
    }

    /** An optional string argument where a blank value counts as absent. */
    public String optionalNonBlank(String name) {
        String value = optionalString(name);
        return value == null || value.isBlank() ? null : value.trim();
    }

    /**
     * Rejects any argument that is not one of the tool's declared arguments.
     *
     * <p>A model that invents a field is told so instead of having the value silently ignored,
     * which keeps "I passed a filter" and "the filter was applied" the same thing.</p>
     */
    public void requireOnly(String... allowedNames) {
        Set<String> allowed = Set.of(allowedNames);
        for (String name : values.keySet()) {
            if (!allowed.contains(name)) {
                throw ToolException.invalidRequest("Unknown argument '" + name + "'");
            }
        }
    }
}
