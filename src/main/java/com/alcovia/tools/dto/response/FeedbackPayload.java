package com.alcovia.tools.dto.response;

import com.alcovia.tools.dto.view.FeedbackView;

/** The {@code data} block of a successful {@code log_feedback} response. */
public record FeedbackPayload(FeedbackView feedback) {
}
