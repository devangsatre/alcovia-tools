package com.alcovia.tools.tool;

import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The tools the service exposes, indexed by the name used in {@code POST /tools/<tool_name>}.
 *
 * <p>The registry is built from the injected {@link Tool} beans, so adding a tool is a matter of
 * adding one component. Two beans claiming the same name is a wiring fault and stops startup.</p>
 *
 * <p>This is the one list of tools: {@code POST /tools/<tool_name>} and {@code GET /tools} both
 * read it, so a tool cannot be callable without being advertised, or advertised without being
 * callable.</p>
 */
@Component
public class ToolRegistry {

    private final Map<String, Tool> toolsByName;
    private final List<Tool> allTools;

    public ToolRegistry(List<Tool> tools) {
        Map<String, Tool> registered = new LinkedHashMap<>();
        for (Tool tool : tools) {
            String name = tool.name();
            if (name == null || name.isBlank()) {
                throw new IllegalStateException("A tool has no name: " + tool.getClass().getName());
            }
            Tool existing = registered.putIfAbsent(name, tool);
            if (existing != null) {
                throw new IllegalStateException(
                        "Two tools claim the name '" + name + "': "
                                + existing.getClass().getName() + " and " + tool.getClass().getName());
            }
        }
        this.toolsByName = Collections.unmodifiableMap(registered);
        this.allTools = registered.values().stream()
                .sorted(Comparator.comparing(Tool::name))
                .toList();
    }

    /** Looks up a tool by its request name. */
    public Optional<Tool> find(String name) {
        return name == null ? Optional.empty() : Optional.ofNullable(toolsByName.get(name));
    }

    /** Every registered tool name. */
    public Set<String> names() {
        return toolsByName.keySet();
    }

    /** Every registered tool, in name order, for the tool listing. */
    public List<Tool> all() {
        return allTools;
    }
}
