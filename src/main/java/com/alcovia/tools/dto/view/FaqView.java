package com.alcovia.tools.dto.view;

import com.alcovia.tools.model.FaqEntry;

/**
 * An FAQ entry as returned by the tools.
 *
 * <p>{@code audience} and {@code category} are not part of this view: the caller is shown the
 * question, the answer and when it was last updated. Which entries are visible to a caller is
 * decided by the tool before a view is built.</p>
 */
public record FaqView(
        String faqId,
        String question,
        String answer,
        String updatedAt) {

    public static FaqView from(FaqEntry faq) {
        return new FaqView(faq.faqId(), faq.question(), faq.answer(), faq.updatedAt());
    }
}
