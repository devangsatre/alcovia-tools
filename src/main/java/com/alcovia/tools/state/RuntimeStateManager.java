package com.alcovia.tools.state;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicReference;

/**
 * Holds the current {@link RuntimeState} and replaces it on reset.
 *
 * <p>A reset is an atomic swap of the whole state object rather than a loop that clears fields,
 * so it cannot leave half-reset state behind, and a reader that already captured the previous
 * state still sees a consistent view.</p>
 */
@Component
public class RuntimeStateManager {

    private final AtomicReference<RuntimeState> current = new AtomicReference<>(new RuntimeState());

    /** The state that tool actions write to. */
    public RuntimeState current() {
        return current.get();
    }

    /** Discards every session override, task and feedback recorded so far. */
    public void reset() {
        current.set(new RuntimeState());
    }
}
