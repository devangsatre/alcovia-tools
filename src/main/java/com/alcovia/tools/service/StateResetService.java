package com.alcovia.tools.service;

import com.alcovia.tools.state.RuntimeStateManager;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * The one way to return the service to its starting state.
 *
 * <p>A reset discards the runtime layer (session overrides, escalation tasks, feedback and
 * their id sequences) and empties the action log. The source datasets are read-only and are
 * never touched, so the next call behaves exactly like a fresh run.</p>
 *
 * <p>Both the public {@code POST /reset} endpoint and the internal
 * {@code POST /internal/state/reset} endpoint call this service so the two can never drift
 * apart. The log is emptied first: if that fails, the runtime state is left as it was rather
 * than half-reset.</p>
 */
@Service
public class StateResetService {

    private final RuntimeStateManager runtimeStates;
    private final ActionsLog actionsLog;

    public StateResetService(RuntimeStateManager runtimeStates, ActionsLog actionsLog) {
        this.runtimeStates = Objects.requireNonNull(runtimeStates, "runtimeStates");
        this.actionsLog = Objects.requireNonNull(actionsLog, "actionsLog");
    }

    /** Clears the action log and discards all runtime state. */
    public void reset() {
        actionsLog.clear();
        runtimeStates.reset();
    }
}
