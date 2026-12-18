package com.alcovia.tools.tool;

import com.alcovia.tools.error.ToolException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Optional;

/**
 * Date parsing for the tool layer.
 *
 * <p>The source data is untidy in two ways that are handled here. Progress-log dates appear both
 * as ISO ({@code 2026-12-07}) and as {@code dd/MM/yyyy} ({@code 17/12/2026}); tool arguments are
 * ISO dates. Comparisons are always done on parsed {@link LocalDate} values, never on the raw
 * strings, so dates in the two source formats sort and filter correctly.</p>
 */
public final class ToolDates {

    private static final DateTimeFormatter DAY_MONTH_YEAR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private ToolDates() {
    }

    /** Parses an ISO {@code yyyy-MM-dd} argument date. */
    public static LocalDate parseArgumentDate(String value, String argumentName) {
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException ex) {
            throw ToolException.invalidRequest(
                    "Argument '" + argumentName + "' must be an ISO date (yyyy-MM-dd)");
        }
    }

    /** Parses a progress-log date, accepting both ISO and {@code dd/MM/yyyy}. */
    public static Optional<LocalDate> parseLogDate(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        String trimmed = value.trim();
        try {
            return Optional.of(LocalDate.parse(trimmed));
        } catch (DateTimeParseException ignored) {
            // fall through to the dd/MM/yyyy format present in the source data
        }
        try {
            return Optional.of(LocalDate.parse(trimmed, DAY_MONTH_YEAR));
        } catch (DateTimeParseException ignored) {
            return Optional.empty();
        }
    }

    /** The ISO form of a date. */
    public static String iso(LocalDate date) {
        return date.toString();
    }
}
