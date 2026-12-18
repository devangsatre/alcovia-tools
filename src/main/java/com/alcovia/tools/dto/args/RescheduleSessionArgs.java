package com.alcovia.tools.dto.args;

/**
 * Arguments of {@code reschedule_session}: the session to move and the new start
 * (an ISO-8601 timestamp with an offset, as in the sample call).
 */
public record RescheduleSessionArgs(String sessionId, String newDatetime) {
}
