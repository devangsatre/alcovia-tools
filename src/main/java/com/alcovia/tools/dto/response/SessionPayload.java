package com.alcovia.tools.dto.response;

import com.alcovia.tools.dto.view.SessionView;

/** The {@code data} block of a successful {@code reschedule_session} response. */
public record SessionPayload(SessionView session) {
}
