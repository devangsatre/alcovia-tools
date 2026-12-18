package com.alcovia.tools.tool;

import com.alcovia.tools.error.ToolException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;

/**
 * Parsing for tool arguments that carry an instant, such as {@code reschedule_session}'s
 * {@code new_datetime}.
 *
 * <p>A new time must be an ISO-8601 date-time with a UTC offset, as in the sample call
 * ({@code 2026-12-28T17:30:00+05:30}). A value that carries a date but no time, or a time but no
 * offset, is not something the tool can safely guess: it asks the caller instead
 * ({@code needs_clarification}). Text that is not a date-time at all is an
 * {@code invalid_request}.</p>
 */
public final class ToolTimestamps {

    private ToolTimestamps() {
    }

    /**
     * Parses an ISO-8601 date-time that carries a UTC offset.
     *
     * @param value        the raw argument value
     * @param argumentName the argument name, used in the error message
     * @throws ToolException {@code needs_clarification} for a date-only or offset-less value,
     *                       {@code invalid_request} for anything that is not a date-time
     */
    public static OffsetDateTime parseInstant(String value, String argumentName) {
        String trimmed = value == null ? "" : value.trim();
        try {
            return OffsetDateTime.parse(trimmed);
        } catch (DateTimeParseException ignored) {
            // Fall through to the partial forms below, which need a different answer.
        }
        if (isLocalDate(trimmed)) {
            throw ToolException.needsClarification(
                    "Argument '" + argumentName + "' has a date but no time; ask for the date, "
                            + "the time and the timezone offset");
        }
        if (isLocalDateTime(trimmed)) {
            throw ToolException.needsClarification(
                    "Argument '" + argumentName + "' has no timezone offset; ask for the time with "
                            + "an offset such as +05:30");
        }
        throw ToolException.invalidRequest(
                "Argument '" + argumentName + "' must be an ISO-8601 date-time with an offset "
                        + "(for example 2026-12-28T17:30:00+05:30)");
    }

    private static boolean isLocalDate(String value) {
        try {
            LocalDate.parse(value);
            return true;
        } catch (DateTimeParseException ex) {
            return false;
        }
    }

    private static boolean isLocalDateTime(String value) {
        try {
            LocalDateTime.parse(value);
            return true;
        } catch (DateTimeParseException ex) {
            return false;
        }
    }
}
