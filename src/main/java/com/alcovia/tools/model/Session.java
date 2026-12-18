package com.alcovia.tools.model;

import java.time.OffsetDateTime;

/**
 * A mentoring session as it appears in sessions.json.
 *
 * <p>{@code start} is kept as the raw ISO-8601 string from the source data (some rows use
 * {@code +05:30}, others {@code Z}) so that nothing reformats the value a caller was given.
 * Use {@link #startAt()} whenever the value has to be compared or sorted.</p>
 *
 * <p>{@code internalNote} and {@code summaryForFamily} are separate fields on purpose: the
 * internal note is mentor-only and the summary is the family-facing text. Both are nullable
 * in the source data.</p>
 */
public record Session(
        String sessionId,
        String studentId,
        String mentorId,
        String mentorName,
        String type,
        String start,
        int durationMin,
        String status,
        String internalNote,
        String summaryForFamily) {

    /** The start time as an offset date-time, so sessions in different offsets sort correctly. */
    public OffsetDateTime startAt() {
        return OffsetDateTime.parse(start);
    }
}
