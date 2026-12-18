package com.alcovia.tools.service;

import com.alcovia.tools.model.MetaInfo;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * The only clock the application is allowed to use.
 *
 * <p>It is built from {@code meta.json}: the reference time is whatever {@code now} says, and
 * the timezone is the assignment timezone. No code path may call {@code LocalDate.now()},
 * {@code OffsetDateTime.now()} or similar, because the assignment is evaluated against a fixed
 * reference date rather than the machine clock.</p>
 */
public final class ReferenceClock {

    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

    private final OffsetDateTime now;
    private final ZoneId zone;

    public ReferenceClock(MetaInfo meta) {
        Objects.requireNonNull(meta, "meta");
        this.now = meta.referenceTime();
        this.zone = meta.zone();
    }

    /** The reference date and time exactly as defined by meta.json. */
    public OffsetDateTime now() {
        return now;
    }

    /** The assignment timezone. */
    public ZoneId zone() {
        return zone;
    }

    /** The reference date, evaluated in the assignment timezone. */
    public LocalDate today() {
        return now.atZoneSameInstant(zone).toLocalDate();
    }

    /** The reference time as an ISO-8601 timestamp with seconds and offset. */
    public String timestamp() {
        return TIMESTAMP_FORMAT.format(now);
    }
}
