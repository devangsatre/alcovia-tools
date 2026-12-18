package com.alcovia.tools.dto.response;

import com.alcovia.tools.tool.Tool;
import com.alcovia.tools.tool.schema.ToolSchema;

import java.util.Objects;

/**
 * One entry of {@code GET /tools}: the name a tool is called by, the description a model reads
 * to decide whether to call it, and the JSON Schema of its arguments.
 */
public record ToolDefinition(String name, String description, ToolSchema schema) {

    public ToolDefinition {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(schema, "schema");
    }

    /** Builds the published definition from a registered tool. */
    public static ToolDefinition from(Tool tool) {
        Objects.requireNonNull(tool, "tool");
        return new ToolDefinition(tool.name(), tool.description(), tool.schema());
    }
}
