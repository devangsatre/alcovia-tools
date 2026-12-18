package com.alcovia.tools.tool;

import com.alcovia.tools.model.Caller;
import com.alcovia.tools.tool.schema.ToolSchema;
import com.alcovia.tools.tool.schema.ToolSchemaBuilder;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The registry is the one list of tools behind both {@code GET /tools} and
 * {@code POST /tools/<tool_name>}: it refuses duplicates and keeps every registered tool.
 */
class ToolRegistryTest {

    @Test
    void everyRegisteredToolIsListedOnceAndInNameOrder() {
        ToolRegistry registry = new ToolRegistry(List.of(tool("zebra"), tool("alpha"), tool("middle")));

        assertEquals(List.of("alpha", "middle", "zebra"),
                registry.all().stream().map(Tool::name).toList());
        assertEquals(3, registry.names().size());
        assertTrue(registry.find("alpha").isPresent());
        assertTrue(registry.find("missing").isEmpty());
    }

    @Test
    void twoToolsClaimingTheSameNameStopStartup() {
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> new ToolRegistry(List.of(tool("list_students"), tool("list_students"))));

        assertTrue(error.getMessage().contains("list_students"));
    }

    @Test
    void aToolWithoutANameStopsStartup() {
        assertThrows(IllegalStateException.class, () -> new ToolRegistry(List.of(tool(" "))));
    }

    private static Tool tool(String name) {
        return new Tool() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public String description() {
                return "A test tool named " + name;
            }

            @Override
            public ToolSchema schema() {
                return ToolSchemaBuilder.object().build();
            }

            @Override
            public Object execute(Caller caller, ToolArgs args) {
                return null;
            }
        };
    }
}
