package com.alcovia.tools.dto.args;

/**
 * Arguments of {@code list_sessions}: the student and an optional status filter
 * (the sample call uses {@code "status": "upcoming"}).
 */
public record ListSessionsArgs(String studentId, String status) {
}
