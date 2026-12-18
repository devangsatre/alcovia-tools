package com.alcovia.tools.tool.impl;

import com.alcovia.tools.auth.AuthorizationService;
import com.alcovia.tools.dto.args.RescheduleSessionArgs;
import com.alcovia.tools.dto.response.SessionPayload;
import com.alcovia.tools.dto.view.SessionView;
import com.alcovia.tools.error.ToolException;
import com.alcovia.tools.model.ActionLogEntry;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.Session;
import com.alcovia.tools.service.ActionsLog;
import com.alcovia.tools.service.DataStore;
import com.alcovia.tools.service.ReferenceClock;
import com.alcovia.tools.state.RuntimeStateManager;
import com.alcovia.tools.tool.Tool;
import com.alcovia.tools.tool.ToolArgs;
import com.alcovia.tools.tool.ToolTimestamps;
import com.alcovia.tools.tool.schema.ToolSchema;
import com.alcovia.tools.tool.schema.ToolSchemaBuilder;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.Objects;

/**
 * {@code reschedule_session}: moves one session to a new time.
 *
 * <p>The session is looked up first so the caller can be authorised against the student it
 * actually belongs to (never against a student id supplied in the request), and the session is
 * updated in {@link com.alcovia.tools.state.RuntimeState} only, so the list_sessions tool sees
 * the new time and the source dataset stays clean.</p>
 *
 * <p>The rules are deliberately narrow. The new time must be an ISO-8601 date-time with a UTC
 * offset and it must not be in the past relative to the assignment reference clock. No other
 * scheduling rule (working hours, clashes, session status) is applied, because the assignment
 * does not define one.</p>
 */
@Component
public class RescheduleSessionTool implements Tool {

    public static final String NAME = ActionLogEntry.RESCHEDULE_SESSION;

    private final DataStore dataStore;
    private final AuthorizationService authorization;
    private final ReferenceClock clock;
    private final RuntimeStateManager runtimeStates;
    private final ActionsLog actionsLog;

    public RescheduleSessionTool(
            DataStore dataStore,
            AuthorizationService authorization,
            ReferenceClock clock,
            RuntimeStateManager runtimeStates,
            ActionsLog actionsLog) {
        this.dataStore = Objects.requireNonNull(dataStore, "dataStore");
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.runtimeStates = Objects.requireNonNull(runtimeStates, "runtimeStates");
        this.actionsLog = Objects.requireNonNull(actionsLog, "actionsLog");
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String description() {
        return "Moves one session to a new start time and records the change in the action log; "
                + "later list_sessions calls show the new time. Use it only when the caller clearly "
                + "asks to move a specific session and has given the new time. Requires session_id "
                + "and new_datetime as an ISO-8601 date-time with a UTC offset (for example "
                + "2026-12-28T17:30:00+05:30); a date-only or offset-less value answers "
                + "needs_clarification, and a time before the current time is refused. The caller "
                + "must be authorised for the student the session belongs to. Changes runtime "
                + "state; nothing is sent to anyone.";
    }

    @Override
    public ToolSchema schema() {
        return ToolSchemaBuilder.object()
                .requiredString("session_id",
                        "ID of the session to move, for example S005. Must be a session of a "
                                + "student the caller is authorised for.")
                .requiredDateTime("new_datetime",
                        "The new start as an ISO-8601 date-time with a UTC offset, for example "
                                + "2026-12-28T17:30:00+05:30. Must not be before the current time.")
                .build();
    }

    @Override
    public Object execute(Caller caller, ToolArgs args) {
        args.requireOnly("session_id", "new_datetime");
        RescheduleSessionArgs typedArgs = new RescheduleSessionArgs(
                args.requireString("session_id"),
                args.requireString("new_datetime"));

        OffsetDateTime newStart = ToolTimestamps.parseInstant(typedArgs.newDatetime(), "new_datetime");
        Session current = dataStore.findSession(typedArgs.sessionId())
                .orElseThrow(() -> ToolException.notFound("No session with id " + typedArgs.sessionId()));

        authorization.requireSessionAccess(caller, current);

        if (newStart.isBefore(clock.now())) {
            throw ToolException.invalidRequest(
                    "Argument 'new_datetime' must not be before the current time ("
                            + clock.timestamp() + ")");
        }

        Session moved = movedTo(current, typedArgs.newDatetime());
        // Record the action before the runtime change: if the log cannot be written, the
        // session must not move. The override itself cannot fail after validation.
        actionsLog.append(ActionLogEntry.rescheduleSession(
                clock.timestamp(), caller, moved, typedArgs.newDatetime()));
        runtimeStates.current().overrideSession(moved);

        return new SessionPayload(SessionView.from(moved));
    }

    private static Session movedTo(Session session, String newStart) {
        return new Session(
                session.sessionId(),
                session.studentId(),
                session.mentorId(),
                session.mentorName(),
                session.type(),
                newStart,
                session.durationMin(),
                session.status(),
                session.internalNote(),
                session.summaryForFamily());
    }
}
