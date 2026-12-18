package com.alcovia.tools.dto.view;

import com.alcovia.tools.model.FeedbackEntry;

/**
 * A feedback entry as returned by {@code log_feedback}: the sample response echoes the new
 * feedback id and the student it belongs to.
 */
public record FeedbackView(
        String feedbackId,
        String studentId) {

    public static FeedbackView from(FeedbackEntry feedback) {
        return new FeedbackView(feedback.feedbackId(), feedback.studentId());
    }
}
