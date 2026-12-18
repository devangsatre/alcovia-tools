package com.alcovia.tools.controller;

import com.alcovia.tools.dto.ToolResponse;
import com.alcovia.tools.dto.response.StateResetPayload;
import com.alcovia.tools.service.StateResetService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

/**
 * {@code POST /reset}: the public assignment endpoint that puts the service back to its starting
 * state.
 *
 * <p>It clears the action log and discards every runtime change (session overrides, escalation
 * tasks, feedback and their id sequences). The source JSON datasets are never modified, so
 * after a reset every call behaves as it would on a fresh start. The internal
 * {@code POST /internal/state/reset} endpoint stays in place and calls the same service.</p>
 */
@RestController
public class ResetController {

    private final StateResetService resetService;

    public ResetController(StateResetService resetService) {
        this.resetService = Objects.requireNonNull(resetService, "resetService");
    }

    @PostMapping("/reset")
    public ToolResponse<StateResetPayload> reset() {
        resetService.reset();
        return ToolResponse.success(new StateResetPayload(true));
    }
}
