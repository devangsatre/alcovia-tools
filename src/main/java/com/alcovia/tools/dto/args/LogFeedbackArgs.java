package com.alcovia.tools.dto.args;

/** Arguments of {@code log_feedback}: the student the feedback is about and its text. */
public record LogFeedbackArgs(String studentId, String text) {
}
