package com.alcovia.tools.tool;

import com.alcovia.tools.model.Caller;
import com.alcovia.tools.tool.schema.ToolSchema;

/**
 * A single callable tool.
 *
 * <p>Every tool receives the already-resolved {@link Caller} and the validated
 * {@link ToolArgs}, and returns the {@code data} payload of a successful response. Failures are
 * signalled with {@link com.alcovia.tools.error.ToolException} so the dispatcher and the
 * exception handler produce the one standard error envelope.</p>
 *
 * <p>A tool also describes itself: {@link #description()} and {@link #schema()} are what
 * {@code GET /tools} publishes to a model deciding which tool to call. Both live next to the
 * argument parsing in {@link #execute} so the description and the JSON Schema cannot drift away
 * from the code that validates the arguments.</p>
 */
public interface Tool {

    /** The tool name exactly as it appears in {@code sample_calls.json}. */
    String name();

    /** What the tool does, when to use it, what it needs and what changes: written for a model. */
    String description();

    /** The JSON Schema of the {@code args} object, matching the parsing done in {@link #execute}. */
    ToolSchema schema();

    /** Runs the tool and returns the payload placed in the {@code data} block. */
    Object execute(Caller caller, ToolArgs args);
}
