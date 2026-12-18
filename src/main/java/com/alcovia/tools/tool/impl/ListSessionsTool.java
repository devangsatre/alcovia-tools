package com.alcovia.tools.tool.impl;

import com.alcovia.tools.auth.AuthorizationService;
import com.alcovia.tools.dto.args.ListSessionsArgs;
import com.alcovia.tools.dto.response.SessionsPayload;
import com.alcovia.tools.dto.view.SessionView;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.Session;
import com.alcovia.tools.service.DataStore;
import com.alcovia.tools.service.ReferenceClock;
import com.alcovia.tools.tool.Tool;
import com.alcovia.tools.tool.ToolArgs;
import com.alcovia.tools.tool.schema.ToolSchema;
import com.alcovia.tools.tool.schema.ToolSchemaBuilder;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * {@code list_sessions}: a student's sessions, optionally narrowed to a time window.
 *
 * <p>Sessions are read through {@link DataStore#sessionsFor(String)} so a rescheduled session
 * shows its new time, and the window is evaluated against the assignment reference clock, never
 * the machine clock. The returned view never carries the mentor's internal note.</p>
 */
@Component
public class ListSessionsTool implements Tool {

    public static final String NAME = "list_sessions";

    private static final Comparator<Session> BY_START =
            Comparator.comparing(Session::startAt).thenComparing(Session::sessionId);

    private final DataStore dataStore;
    private final AuthorizationService authorization;
    private final ReferenceClock clock;

    public ListSessionsTool(
            DataStore dataStore,
            AuthorizationService authorization,
            ReferenceClock clock) {
        this.dataStore = Objects.requireNonNull(dataStore, "dataStore");
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String description() {
        return "Returns a student's sessions with their time, mentor, type, status and summary; "
                + "mentor internal notes are never included. Use it to answer when the next "
                + "session is or what happened in past ones. Requires student_id; the optional "
                + "status limits the list to 'upcoming' or 'past' relative to the current "
                + "reference time (omit it for every session). Read-only, and it reflects any "
                + "session rescheduled earlier through reschedule_session.";
    }

    @Override
    public ToolSchema schema() {
        return ToolSchemaBuilder.object()
                .requiredString("student_id",
                        "ID of the student whose sessions are wanted, for example ST001. Must be a "
                                + "student the caller is authorised for.")
                .optionalEnumeration("status",
                        "Optional time filter: 'upcoming' for sessions at or after the current time, "
                                + "'past' for sessions before it. These two lower-case values are the "
                                + "advertised choices and are matched case-insensitively (for example "
                                + "'Upcoming' is accepted). Omit it to return every session.",
                        List.of("upcoming", "past"))
                .build();
    }

    @Override
    public Object execute(Caller caller, ToolArgs args) {
        args.requireOnly("student_id", "status");
        ListSessionsArgs typedArgs = new ListSessionsArgs(
                args.requireString("student_id"),
                args.optionalNonBlank("status"));
        Optional<SessionWindow> window = SessionWindow.parse(typedArgs.status());

        authorization.requireStudentAccess(caller, typedArgs.studentId());

        OffsetDateTime now = clock.now();
        List<SessionView> sessions = dataStore.sessionsFor(typedArgs.studentId()).stream()
                .filter(session -> window.isEmpty() || window.get().accepts(session.startAt(), now))
                .sorted(BY_START)
                .map(SessionView::from)
                .toList();

        return new SessionsPayload(sessions);
    }
}
