package com.alcovia.tools.tool.impl;

import com.alcovia.tools.auth.AuthorizationService;
import com.alcovia.tools.dto.args.LogFeedbackArgs;
import com.alcovia.tools.dto.response.FeedbackPayload;
import com.alcovia.tools.dto.view.FeedbackView;
import com.alcovia.tools.model.ActionLogEntry;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.FeedbackEntry;
import com.alcovia.tools.service.ActionsLog;
import com.alcovia.tools.service.DataStore;
import com.alcovia.tools.service.ReferenceClock;
import com.alcovia.tools.state.RuntimeStateManager;
import com.alcovia.tools.tool.Tool;
import com.alcovia.tools.tool.ToolArgs;
import com.alcovia.tools.tool.schema.ToolSchema;
import com.alcovia.tools.tool.schema.ToolSchemaBuilder;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * {@code log_feedback}: records a feedback or complaint entry for a student.
 *
 * <p>The text is stored verbatim (only trimmed for stray edge whitespace) so what the family
 * or the teen wrote is what was kept. The entry lives in
 * {@link com.alcovia.tools.state.RuntimeState} with a timestamp from the assignment reference
 * clock, and a successful call is appended to the action log.</p>
 */
@Component
public class LogFeedbackTool implements Tool {

    public static final String NAME = ActionLogEntry.LOG_FEEDBACK;

    private final DataStore dataStore;
    private final AuthorizationService authorization;
    private final ReferenceClock clock;
    private final RuntimeStateManager runtimeStates;
    private final ActionsLog actionsLog;

    public LogFeedbackTool(
            DataStore dataStore,
            AuthorizationService authorization,
            ReferenceClock clock,
            RuntimeStateManager runtimeStates,
            ActionsLog actionsLog) {
        this.dataStore = Objects.requireNonNull(dataStore, "dataStore");
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.runtimeStates = Objects.requireNonNull(runtimeStates, "runtimeStates");
        this.actionsLog = Objects.requireNonNull(actionsLog, "actionsLog");
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String description() {
        return "Records feedback or a complaint about a student and appends it to the action log; "
                + "the text is stored trimmed, exactly as given. Use it when a teen or parent wants "
                + "to say how something is going or raise a complaint. Requires student_id and the "
                + "free-text 'text'; the caller must be authorised for that student. Changes "
                + "runtime state, and nothing is sent to anyone.";
    }

    @Override
    public ToolSchema schema() {
        return ToolSchemaBuilder.object()
                .requiredString("student_id",
                        "ID of the student the feedback is about, for example ST001. Must be a "
                                + "student the caller is authorised for.")
                .requiredString("text",
                        "The feedback or complaint text to record, stored trimmed as given.")
                .build();
    }

    @Override
    public Object execute(Caller caller, ToolArgs args) {
        args.requireOnly("student_id", "text");
        LogFeedbackArgs typedArgs = new LogFeedbackArgs(
                args.requireString("student_id"),
                args.requireString("text"));

        authorization.requireStudentAccess(caller, typedArgs.studentId());

        String timestamp = clock.timestamp();
        FeedbackEntry feedback = runtimeStates.current()
                .createFeedback(typedArgs.studentId(), typedArgs.text(), timestamp);
        try {
            actionsLog.append(ActionLogEntry.feedback(timestamp, caller, feedback));
        } catch (RuntimeException ex) {
            runtimeStates.current().removeFeedback(feedback.feedbackId());
            throw ex;
        }

        return new FeedbackPayload(FeedbackView.from(feedback));
    }
}
