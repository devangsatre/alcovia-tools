package com.alcovia.tools.dto.response;

import com.alcovia.tools.dto.view.ProgressEntryView;

import java.util.List;

/** The {@code data} block of a successful {@code get_progress} response. */
public record ProgressPayload(List<ProgressEntryView> entries) {

    public ProgressPayload {
        entries = entries == null ? List.of() : List.copyOf(entries);
    }
}
