package com.alcovia.tools.model;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * One line of {@code actions_log.jsonl}: a successful action tool call.
 *
 * <p>The log is an audit trail rather than a copy of the domain records, so it carries the
 * action name, the caller, the identifiers the action touched and the reference timestamp.
 * Fields that do not apply to an action are omitted instead of written as {@code null}, which
 * keeps every line readable on its own.</p>
 *
 * <p>Only successful calls are recorded: a refused or invalid call never produces an entry.</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ActionLogEntry(
        String timestamp,
        String action,
        String callerId,
        String callerRole,
        String studentId,
        String sessionId,
        String newDatetime,
        String coachId,
        String reason,
        String taskId,
        String feedbackId) {

    public static final String RESCHEDULE_SESSION = "reschedule_session";
    public static final String ESCALATE_TO_COACH = "escalate_to_coach";
    public static final String LOG_FEEDBACK = "log_feedback";

    /** The record of a successful {@code reschedule_session} call. */
    public static ActionLogEntry rescheduleSession(
            String timestamp, Caller caller, Session moved, String newDatetime) {
        return new ActionLogEntry(
                timestamp,
                RESCHEDULE_SESSION,
                caller.id(),
                caller.role().value(),
                moved.studentId(),
                moved.sessionId(),
                newDatetime,
                null,
                null,
                null,
                null);
    }

    /** The record of a successful {@code escalate_to_coach} call. */
    public static ActionLogEntry escalation(String timestamp, Caller caller, EscalationTask task) {
        return new ActionLogEntry(
                timestamp,
                ESCALATE_TO_COACH,
                caller.id(),
                caller.role().value(),
                task.studentId(),
                null,
                null,
                task.coachId(),
                task.reason(),
                task.taskId(),
                null);
    }

    /** The record of a successful {@code log_feedback} call. */
    public static ActionLogEntry feedback(String timestamp, Caller caller, FeedbackEntry feedback) {
        return new ActionLogEntry(
                timestamp,
                LOG_FEEDBACK,
                caller.id(),
                caller.role().value(),
                feedback.studentId(),
                null,
                null,
                null,
                null,
                null,
                feedback.feedbackId());
    }
}
