package com.alcovia.tools.dto.view;

/**
 * A progress log entry as returned by the tools.
 *
 * <p>{@code logged_by} is not part of this view: the sample response only exposes the id, the
 * student, the date and the text. The date is always the normalised ISO form and the student id
 * is the canonical one from the request, so {@code get_progress} builds this view itself after
 * untangling the source rows (mixed date formats, stray student-id casing).</p>
 */
public record ProgressEntryView(
        String logId,
        String studentId,
        String date,
        String text) {
}
