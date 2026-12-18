package com.alcovia.tools.tool.schema;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Builds the {@link ToolSchema} a tool declares, so each declaration reads as the list of
 * arguments the tool parses: required arguments first, optional arguments after.
 *
 * <p>Mistakes that would make a schema disagree with the implementation are refused at build
 * time: a required argument that was never declared, or an argument declared twice.</p>
 */
public final class ToolSchemaBuilder {

    private final Map<String, SchemaProperty> properties = new LinkedHashMap<>();
    private final List<String> required = new ArrayList<>();

    private ToolSchemaBuilder() {
    }

    /** Starts an object schema; every tool's arguments arrive as a JSON object. */
    public static ToolSchemaBuilder object() {
        return new ToolSchemaBuilder();
    }

    /** An argument the tool refuses to run without ({@code ToolArgs.requireString}). */
    public ToolSchemaBuilder requiredString(String name, String description) {
        return required(name, SchemaProperty.string(description));
    }

    /** An argument the tool accepts but does not need ({@code ToolArgs.optionalString}). */
    public ToolSchemaBuilder optionalString(String name, String description) {
        return optional(name, SchemaProperty.string(description));
    }

    /** An optional argument the tool restricts to a fixed set of values. */
    public ToolSchemaBuilder optionalEnumeration(String name, String description, List<String> values) {
        return optional(name, SchemaProperty.enumeration(description, values));
    }

    /** A required ISO-8601 date-time with a UTC offset ({@code ToolTimestamps}). */
    public ToolSchemaBuilder requiredDateTime(String name, String description) {
        return required(name, SchemaProperty.dateTime(description));
    }

    /** An optional ISO date, {@code yyyy-MM-dd} ({@code ToolDates}). */
    public ToolSchemaBuilder optionalDate(String name, String description) {
        return optional(name, SchemaProperty.date(description));
    }

    /** The finished schema; unknown properties are always rejected by the tool layer. */
    public ToolSchema build() {
        for (String name : required) {
            if (!properties.containsKey(name)) {
                throw new IllegalStateException("Required argument '" + name + "' has no property");
            }
        }
        return new ToolSchema(ToolSchema.OBJECT_TYPE, properties, required, false);
    }

    private ToolSchemaBuilder required(String name, SchemaProperty property) {
        declare(name, property);
        required.add(name);
        return this;
    }

    private ToolSchemaBuilder optional(String name, SchemaProperty property) {
        declare(name, property);
        return this;
    }

    private void declare(String name, SchemaProperty property) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(property, "property");
        if (properties.putIfAbsent(name, property) != null) {
            throw new IllegalStateException("Argument '" + name + "' is declared twice");
        }
    }
}
