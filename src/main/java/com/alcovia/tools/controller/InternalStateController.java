package com.alcovia.tools.controller;

import com.alcovia.tools.dto.ToolResponse;
import com.alcovia.tools.dto.response.StateResetPayload;
import com.alcovia.tools.service.StateResetService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

/**
 * Resets the runtime state between runs.
 *
 * <p>Tool actions (a rescheduled session, an escalation task, a feedback entry) live in
 * {@link com.alcovia.tools.state.RuntimeStateManager} and never touch the source files. This
 * endpoint discards them — and the action log — so the next run starts again from the clean
 * baseline in the JSON datasets. It is an internal endpoint, not one of the eight tools; the
 * public assignment endpoint is {@code POST /reset}, and both go through
 * {@link StateResetService} so they cannot behave differently.</p>
 */
@RestController
@RequestMapping("/internal/state")
public class InternalStateController {

    private final StateResetService resetService;

    public InternalStateController(StateResetService resetService) {
        this.resetService = Objects.requireNonNull(resetService, "resetService");
    }

    @PostMapping("/reset")
    public ToolResponse<StateResetPayload> reset() {
        resetService.reset();
        return ToolResponse.success(new StateResetPayload(true));
    }
}
