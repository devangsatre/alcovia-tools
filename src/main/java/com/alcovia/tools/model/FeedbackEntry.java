package com.alcovia.tools.model;

/**
 * A feedback entry created by the {@code log_feedback} tool.
 *
 * <p>This is runtime state only: feedback does not exist in the source datasets and disappears
 * on a runtime reset.</p>
 */
public record FeedbackEntry(
        String feedbackId,
        String studentId,
        String text,
        String createdAt) {
}
