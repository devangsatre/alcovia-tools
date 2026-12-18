package com.alcovia.tools.dto.response;

import com.alcovia.tools.dto.view.SessionView;

import java.util.List;

/** The {@code data} block of a successful {@code list_sessions} response. */
public record SessionsPayload(List<SessionView> sessions) {

    public SessionsPayload {
        sessions = sessions == null ? List.of() : List.copyOf(sessions);
    }
}
