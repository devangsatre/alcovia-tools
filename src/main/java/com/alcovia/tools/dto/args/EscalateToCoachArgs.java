package com.alcovia.tools.dto.args;

/**
 * Arguments of {@code escalate_to_coach}: the student, a reason code
 * (the sample call uses {@code "mentor_change"}) and the description to pass on.
 */
public record EscalateToCoachArgs(String studentId, String reason, String summary) {
}
