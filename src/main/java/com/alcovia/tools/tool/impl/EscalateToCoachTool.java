package com.alcovia.tools.tool.impl;

import com.alcovia.tools.auth.AuthorizationService;
import com.alcovia.tools.dto.args.EscalateToCoachArgs;
import com.alcovia.tools.dto.response.TaskPayload;
import com.alcovia.tools.dto.view.TaskView;
import com.alcovia.tools.error.ToolException;
import com.alcovia.tools.model.ActionLogEntry;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.Coach;
import com.alcovia.tools.model.EscalationTask;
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
 * {@code escalate_to_coach}: creates a task for the student's assigned coach.
 *
 * <p>The coach is resolved from the source relationships ({@link DataStore#coachFor(String)}),
 * never from the request, so a caller cannot redirect an escalation to a coach of their
 * choosing. Nothing is sent to anyone: the task exists only in
 * {@link com.alcovia.tools.state.RuntimeState} and in the action log.</p>
 */
@Component
public class EscalateToCoachTool implements Tool {

    public static final String NAME = ActionLogEntry.ESCALATE_TO_COACH;

    private final DataStore dataStore;
    private final AuthorizationService authorization;
    private final ReferenceClock clock;
    private final RuntimeStateManager runtimeStates;
    private final ActionsLog actionsLog;

    public EscalateToCoachTool(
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
        return "Creates a task for the student's assigned coach and records it in the action log; "
                + "the coach is resolved from the data and can never be chosen by the caller. Use it "
                + "when a teen or parent asks for a person's help, for example a mentor change or "
                + "a concern. Requires student_id, a short reason code such as 'mentor_change' and "
                + "a summary of the issue; the caller must be authorised for the student. Changes "
                + "runtime state, and nothing is sent to anyone.";
    }

    @Override
    public ToolSchema schema() {
        return ToolSchemaBuilder.object()
                .requiredString("student_id",
                        "ID of the student the request is about, for example ST001. Must be a "
                                + "student the caller is authorised for.")
                .requiredString("reason",
                        "Short machine-readable reason code for the escalation, for example "
                                + "'mentor_change'.")
                .requiredString("summary",
                        "The description of what needs attention, passed on to the student's coach.")
                .build();
    }

    @Override
    public Object execute(Caller caller, ToolArgs args) {
        args.requireOnly("student_id", "reason", "summary");
        EscalateToCoachArgs typedArgs = new EscalateToCoachArgs(
                args.requireString("student_id"),
                args.requireString("reason"),
                args.requireString("summary"));

        authorization.requireStudentAccess(caller, typedArgs.studentId());

        Coach coach = dataStore.coachFor(typedArgs.studentId())
                .orElseThrow(() -> ToolException.notFound(
                        "No coach is assigned to student " + typedArgs.studentId()));

        String timestamp = clock.timestamp();
        EscalationTask task = runtimeStates.current().createTask(
                typedArgs.studentId(),
                coach.coachId(),
                typedArgs.reason(),
                typedArgs.summary(),
                timestamp);
        try {
            actionsLog.append(ActionLogEntry.escalation(timestamp, caller, task));
        } catch (RuntimeException ex) {
            runtimeStates.current().removeTask(task.taskId());
            throw ex;
        }

        return new TaskPayload(TaskView.from(task));
    }
}
