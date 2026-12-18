package com.alcovia.tools.tool.schema;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The JSON Schema a model reads for one tool's {@code args} object.
 *
 * <p>The schema always describes an object whose properties are the arguments the tool actually
 * accepts and whose {@code required} list is the arguments {@code ToolArgs.requireString} insists
 * on. {@code additionalProperties} is false because every tool calls {@code ToolArgs.requireOnly}
 * and an unknown argument is an {@code invalid_request}; advertising anything else would tell a
 * model that invented arguments are acceptable when they are not.</p>
 *
 * <p>The {@code additionalProperties} and {@code enum} keywords are pinned with explicit
 * {@code @JsonProperty} names because the application-wide mapper renames camelCase fields to
 * snake_case, and JSON Schema keywords are not snake_case.</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ToolSchema(
        String type,
        Map<String, SchemaProperty> properties,
        List<String> required,
        @JsonProperty("additionalProperties") boolean additionalProperties) {

    public static final String OBJECT_TYPE = "object";

    public ToolSchema {
        Objects.requireNonNull(type, "type");
        properties = Collections.unmodifiableMap(new LinkedHashMap<>(properties == null ? Map.of() : properties));
        required = required == null ? List.of() : List.copyOf(required);
    }
}
