package com.alcovia.tools.model;

/**
 * An escalation task created by the {@code escalate_to_coach} tool.
 *
 * <p>This is runtime state only: tasks do not exist in the source datasets and disappear on a
 * runtime reset. {@code createdAt} is an ISO-8601 timestamp produced from the assignment
 * reference clock, never from the machine clock.</p>
 */
public record EscalationTask(
        String taskId,
        String studentId,
        String coachId,
        String reason,
        String summary,
        String createdAt) {
}
