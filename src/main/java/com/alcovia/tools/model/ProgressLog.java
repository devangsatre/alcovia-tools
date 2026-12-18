package com.alcovia.tools.model;

/**
 * A progress log entry as it appears in progress_logs.json.
 *
 * <p>{@code date} is kept verbatim: the source data mixes ISO dates ({@code 2026-12-07}) with
 * {@code dd/MM/yyyy} values, and normalising them is a tool-level concern, not a loading one.
 * {@code studentId} is likewise kept verbatim even where the source data has stray casing.</p>
 */
public record ProgressLog(
        String logId,
        String studentId,
        String date,
        String text,
        String loggedBy) {
}
