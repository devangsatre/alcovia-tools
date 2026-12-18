package com.alcovia.tools.dto.view;

import com.alcovia.tools.model.Session;

/**
 * A session as returned by the tools.
 *
 * <p>{@code summary} is the mentor's family-facing text ({@code summary_for_family}); it is
 * {@code null} when the mentor left it blank, matching the sample response. The internal note
 * is deliberately absent from this view.</p>
 */
public record SessionView(
        String sessionId,
        String studentId,
        String type,
        String mentorName,
        String start,
        int durationMin,
        String status,
        String summary) {

    public static SessionView from(Session session) {
        return new SessionView(
                session.sessionId(),
                session.studentId(),
                session.type(),
                session.mentorName(),
                session.start(),
                session.durationMin(),
                session.status(),
                blankToNull(session.summaryForFamily()));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
