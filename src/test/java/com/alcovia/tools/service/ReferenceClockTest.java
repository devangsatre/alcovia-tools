package com.alcovia.tools.service;

import com.alcovia.tools.model.MetaInfo;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReferenceClockTest {

    @Test
    void usesTheReferenceTimeAndTimezoneFromMetaJson() {
        ReferenceClock clock = new ReferenceClock(
                new MetaInfo("2026-12-21T10:00:00+05:30", "Asia/Kolkata", "note"));

        assertEquals(OffsetDateTime.parse("2026-12-21T10:00:00+05:30"), clock.now());
        assertEquals(ZoneId.of("Asia/Kolkata"), clock.zone());
        assertEquals(LocalDate.of(2026, 12, 21), clock.today());
        assertEquals("2026-12-21T10:00:00+05:30", clock.timestamp());
    }

    @Test
    void todayIsEvaluatedInTheAssignmentTimezone() {
        ReferenceClock clock = new ReferenceClock(
                new MetaInfo("2026-12-20T23:30:00Z", "Asia/Kolkata", ""));

        assertEquals(LocalDate.of(2026, 12, 21), clock.today());
    }
}
