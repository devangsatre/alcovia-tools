package com.alcovia.tools.tool.impl;

import com.alcovia.tools.error.ToolException;

import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Optional;

/**
 * The two time windows {@code list_sessions} accepts for its optional {@code status} filter.
 *
 * <p>The window is decided by comparing the session's start instant with the assignment reference
 * time, never with the {@code status} field stored on the session row: the source data has a
 * session that has already happened but is still marked {@code scheduled} because the sheet was
 * not updated, and a few rows use a {@code Z} offset rather than {@code +05:30}. Both are handled
 * once here so every comparison is an instant comparison.</p>
 */
public enum SessionWindow {

    /** Sessions that start at or after the reference time. */
    UPCOMING("upcoming") {
        @Override
        public boolean accepts(OffsetDateTime start, OffsetDateTime now) {
            return !start.isBefore(now);
        }
    },

    /** Sessions that started before the reference time. */
    PAST("past") {
        @Override
        public boolean accepts(OffsetDateTime start, OffsetDateTime now) {
            return start.isBefore(now);
        }
    };

    private final String value;

    SessionWindow(String value) {
        this.value = value;
    }

    /** Decides whether a session with this start instant belongs to the window. */
    public abstract boolean accepts(OffsetDateTime start, OffsetDateTime now);

    /**
     * Parses the {@code status} argument.
     *
     * @return the window, or empty when the argument is absent or blank (no filter)
     * @throws ToolException {@code invalid_request} for any other value
     */
    public static Optional<SessionWindow> parse(String status) {
        if (status == null || status.isBlank()) {
            return Optional.empty();
        }
        String normalised = status.trim().toLowerCase(Locale.ROOT);
        for (SessionWindow window : values()) {
            if (window.value.equals(normalised)) {
                return Optional.of(window);
            }
        }
        throw ToolException.invalidRequest(
                "Argument 'status' must be 'upcoming' or 'past'");
    }
}
