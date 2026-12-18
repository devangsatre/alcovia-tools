package com.alcovia.tools.dto.response;

import com.alcovia.tools.dto.view.TaskView;

/** The {@code data} block of a successful {@code escalate_to_coach} response. */
public record TaskPayload(TaskView task) {
}
