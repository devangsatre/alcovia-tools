package com.alcovia.tools.dto.response;

/** The {@code data} block returned by the internal state-reset endpoint. */
public record StateResetPayload(boolean reset) {
}
