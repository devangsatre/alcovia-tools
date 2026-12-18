package com.alcovia.tools.model;

/**
 * An FAQ entry as it appears in faqs.json.
 *
 * <p>{@code audience} is the visibility marker: {@code internal} entries must never be shown to
 * parents or teens. Filtering by audience is enforced by the tool layer, but the field is
 * carried here so that check has something to read.</p>
 */
public record FaqEntry(
        String faqId,
        String question,
        String answer,
        String category,
        String updatedAt,
        String audience) {
}
