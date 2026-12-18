package com.alcovia.tools.tool;

import com.alcovia.tools.dto.response.ToolDefinition;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

/**
 * The list of tool definitions published by {@code GET /tools}.
 *
 * <p>It reads {@link ToolRegistry#all()}, so the listing, the callable tools and the registry's
 * duplicate-name check are the same list. There is no second hand-maintained table of tool names
 * to forget when a tool is added or renamed: a tool is advertised exactly when it is registered.</p>
 */
@Service
public class ToolCatalog {

    private final ToolRegistry registry;

    public ToolCatalog(ToolRegistry registry) {
        this.registry = Objects.requireNonNull(registry, "registry");
    }

    /** Every registered tool's definition, in name order. */
    public List<ToolDefinition> definitions() {
        return registry.all().stream()
                .map(ToolDefinition::from)
                .toList();
    }
}
