package com.alcovia.tools.dto.view;

import com.alcovia.tools.model.EscalationTask;

/**
 * An escalation task as returned by {@code escalate_to_coach}: the sample response carries the
 * task id, the student, the assigned coach and the reason. The free-text summary stays internal
 * to the task record.
 */
public record TaskView(
        String taskId,
        String studentId,
        String coachId,
        String reason) {

    public static TaskView from(EscalationTask task) {
        return new TaskView(
                task.taskId(),
                task.studentId(),
                task.coachId(),
                task.reason());
    }
}
