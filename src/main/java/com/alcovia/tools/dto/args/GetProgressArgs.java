package com.alcovia.tools.dto.args;

/**
 * Arguments of {@code get_progress}: the student and the inclusive date range
 * ({@code from} and {@code to} are ISO dates in the sample call).
 */
public record GetProgressArgs(String studentId, String from, String to) {
}
