package com.alcovia.tools.dto.response;

import java.util.List;
import java.util.Objects;

/**
 * The {@code data} block of {@code GET /tools}: every registered tool, each with a name, a
 * description and a JSON Schema for its arguments.
 */
public record ToolCatalogPayload(List<ToolDefinition> tools) {

    public ToolCatalogPayload {
        Objects.requireNonNull(tools, "tools");
        tools = List.copyOf(tools);
    }
}
