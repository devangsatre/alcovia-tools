package com.alcovia.tools.dto.response;

import com.alcovia.tools.dto.view.FaqView;

import java.util.List;

/** The {@code data} block of a successful {@code search_faqs} response. */
public record FaqResultsPayload(List<FaqView> results) {

    public FaqResultsPayload {
        results = results == null ? List.of() : List.copyOf(results);
    }
}
