package com.alcovia.tools.tool.schema;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Objects;

/**
 * One argument property of a tool's JSON Schema.
 *
 * <p>Every argument the tools accept is a string: {@code ToolArgs} rejects any other JSON type
 * as {@code invalid_request}. The optional {@code format} and {@code enum} keywords are only
 * emitted when the implementation actually enforces the narrower shape (an ISO date, a known
 * window), so the schema never promises a restriction the code does not apply.</p>
 *
 * @param type        always {@code string}
 * @param description what the argument means for a model deciding what to pass
 * @param format      JSON Schema {@code format} hint ({@code date} or {@code date-time}), or null
 * @param values      the allowed values when the implementation restricts them, or null
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SchemaProperty(
        String type,
        String description,
        String format,
        @JsonProperty("enum") List<String> values) {

    public static final String STRING_TYPE = "string";
    public static final String DATE_FORMAT = "date";
    public static final String DATE_TIME_FORMAT = "date-time";

    public SchemaProperty {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(description, "description");
        values = values == null ? null : List.copyOf(values);
    }

    /** A plain string argument. */
    public static SchemaProperty string(String description) {
        return new SchemaProperty(STRING_TYPE, description, null, null);
    }

    /** A string argument whose value must match the given JSON Schema {@code format}. */
    public static SchemaProperty formattedString(String description, String format) {
        return new SchemaProperty(STRING_TYPE, description, format, null);
    }

    /** A string argument restricted to the given values. */
    public static SchemaProperty enumeration(String description, List<String> values) {
        return new SchemaProperty(STRING_TYPE, description, null, values);
    }

    /** An ISO date, {@code yyyy-MM-dd}, as parsed by {@code ToolDates}. */
    public static SchemaProperty date(String description) {
        return formattedString(description, DATE_FORMAT);
    }

    /** An ISO-8601 date-time with a UTC offset, as parsed by {@code ToolTimestamps}. */
    public static SchemaProperty dateTime(String description) {
        return formattedString(description, DATE_TIME_FORMAT);
    }
}
