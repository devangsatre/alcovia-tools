package com.alcovia.tools.model;

import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * The contents of meta.json. The assignment's reference date and time live here and
 * nowhere else: no part of the application may read the machine clock.
 */
public record MetaInfo(
        String now,
        String timezone,
        String note) {

    /** The reference date/time as an offset date-time (the ISO-8601 value stored in meta.json). */
    public OffsetDateTime referenceTime() {
        if (now == null || now.isBlank()) {
            throw new IllegalStateException("meta.json does not define 'now'");
        }
        return OffsetDateTime.parse(now.trim());
    }

    /** The assignment timezone (for example {@code Asia/Kolkata}). */
    public ZoneId zone() {
        if (timezone == null || timezone.isBlank()) {
            throw new IllegalStateException("meta.json does not define 'timezone'");
        }
        return ZoneId.of(timezone.trim());
    }
}
