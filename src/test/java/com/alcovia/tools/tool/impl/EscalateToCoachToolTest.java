package com.alcovia.tools.tool.impl;

import com.alcovia.tools.auth.AuthorizationService;
import com.alcovia.tools.dataset.SourceDataset;
import com.alcovia.tools.dto.response.TaskPayload;
import com.alcovia.tools.dto.view.TaskView;
import com.alcovia.tools.error.ErrorCode;
import com.alcovia.tools.error.ToolException;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.Coach;
import com.alcovia.tools.model.EscalationTask;
import com.alcovia.tools.model.Role;
import com.alcovia.tools.model.Student;
import com.alcovia.tools.service.ActionsLog;
import com.alcovia.tools.service.DataStore;
import com.alcovia.tools.service.ReferenceClock;
import com.alcovia.tools.state.RuntimeStateManager;
import com.alcovia.tools.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EscalateToCoachToolTest {

    private static final String SUMMARY =
            "Parent asked to change Vivaan's mentor because the current session timings clash "
                    + "with his football practice. They prefer weekday evenings after 6 PM.";

    @TempDir
    Path tempDir;

    private RuntimeStateManager runtimeStates;
    private DataStore dataStore;
    private ActionsLog actionsLog;
    private EscalateToCoachTool tool;
    private Path logFile;
    private JsonMapper jsonMapper;

    @BeforeEach
    void setUp() {
        runtimeStates = new RuntimeStateManager();
        dataStore = TestData.dataStore(runtimeStates);
        jsonMapper = TestData.jsonMapper();
        logFile = tempDir.resolve("actions_log.jsonl");
        actionsLog = new ActionsLog(logFile.toString(), jsonMapper);
        AuthorizationService authorization = new AuthorizationService(dataStore);
        ReferenceClock clock = new ReferenceClock(dataStore.meta());
        tool = new EscalateToCoachTool(dataStore, authorization, clock, runtimeStates, actionsLog);
    }

    @Test
    void theSampleParentEscalationCreatesATaskForTheAssignedCoach() {
        TaskPayload payload = execute(new Caller("P009", Role.PARENT),
                "{\"student_id\":\"ST009\",\"reason\":\"mentor_change\",\"summary\":\"" + SUMMARY + "\"}");

        TaskView view = payload.task();
        assertEquals("T-0001", view.taskId());
        assertEquals("ST009", view.studentId());
        assertEquals("C02", view.coachId());
        assertEquals("mentor_change", view.reason());

        List<EscalationTask> tasks = dataStore.tasks();
        assertEquals(1, tasks.size());
        EscalationTask stored = tasks.get(0);
        assertEquals("T-0001", stored.taskId());
        assertEquals("ST009", stored.studentId());
        assertEquals("C02", stored.coachId());
        assertEquals(SUMMARY, stored.summary());
        assertEquals("2026-12-21T10:00:00+05:30", stored.createdAt());
    }

    @Test
    void aTeenAndTheAssignedCoachCanEscalateForTheStudent() {
        TaskPayload byTeen = execute(new Caller("ST010", Role.TEEN),
                "{\"student_id\":\"ST010\",\"reason\":\"other\",\"summary\":\"Needs a check-in.\"}");
        assertEquals("C03", byTeen.task().coachId());
        assertEquals("T-0001", byTeen.task().taskId());

        TaskPayload byCoach = execute(new Caller("C02", Role.COACH),
                "{\"student_id\":\"ST009\",\"reason\":\"mentor_change\",\"summary\":\"Timing clash.\"}");
        assertEquals("C02", byCoach.task().coachId());
        assertEquals("T-0002", byCoach.task().taskId());
    }

    @Test
    void anUnrelatedParentTeenOrUnassignedCoachIsRefused() {
        String args = "{\"student_id\":\"ST009\",\"reason\":\"mentor_change\",\"summary\":\"x\"}";

        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("P001", Role.PARENT), args)).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("ST001", Role.TEEN), args)).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("C01", Role.COACH), args)).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("C99", Role.COACH), args)).code());

        assertTrue(dataStore.tasks().isEmpty());
        assertFalse(Files.exists(logFile));
    }

    @Test
    void anUnknownStudentIsNotFound() {
        assertEquals(ErrorCode.NOT_FOUND, errorFor(() -> execute(new Caller("P001", Role.PARENT),
                "{\"student_id\":\"ST999\",\"reason\":\"other\",\"summary\":\"x\"}")).code());
    }

    @Test
    void missingOrBlankArgumentsAreInvalidRequests() {
        Caller parent = new Caller("P009", Role.PARENT);

        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(parent, "{}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(parent,
                "{\"student_id\":\"ST009\",\"reason\":\"mentor_change\"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(parent,
                "{\"student_id\":\"ST009\",\"summary\":\"x\"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(parent,
                "{\"reason\":\"mentor_change\",\"summary\":\"x\"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(parent,
                "{\"student_id\":\"ST009\",\"reason\":\"  \",\"summary\":\"x\"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(parent,
                "{\"student_id\":\"ST009\",\"reason\":\"other\",\"summary\":\"  \"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(parent,
                "{\"student_id\":\"ST009\",\"reason\":\"other\",\"summary\":\"x\",\"coach_id\":\"C01\"}")).code());

        assertTrue(dataStore.tasks().isEmpty());
        assertFalse(Files.exists(logFile));
    }

    @Test
    void aSuccessfulEscalationAppendsOneJsonLineToTheLog() throws Exception {
        execute(new Caller("P009", Role.PARENT),
                "{\"student_id\":\"ST009\",\"reason\":\"mentor_change\",\"summary\":\"Timing clash.\"}");

        List<String> lines = Files.readAllLines(logFile);
        assertEquals(1, lines.size());
        JsonNode entry = jsonMapper.readTree(lines.get(0));
        assertEquals("escalate_to_coach", entry.get("action").asString());
        assertEquals("P009", entry.get("caller_id").asString());
        assertEquals("parent", entry.get("caller_role").asString());
        assertEquals("ST009", entry.get("student_id").asString());
        assertEquals("C02", entry.get("coach_id").asString());
        assertEquals("mentor_change", entry.get("reason").asString());
        assertEquals("T-0001", entry.get("task_id").asString());
        assertEquals("2026-12-21T10:00:00+05:30", entry.get("timestamp").asString());
        assertFalse(entry.has("summary"));
    }

    @Test
    void aFailedEscalationDoesNotConsumeATaskIdOrWriteToTheLog() {
        assertThrows(ToolException.class, () -> execute(new Caller("P001", Role.PARENT),
                "{\"student_id\":\"ST009\",\"reason\":\"mentor_change\",\"summary\":\"x\"}"));

        TaskPayload next = execute(new Caller("P009", Role.PARENT),
                "{\"student_id\":\"ST009\",\"reason\":\"mentor_change\",\"summary\":\"x\"}");
        assertEquals("T-0001", next.task().taskId());
        assertEquals(1, actionsLog.entries().size());
    }

    @Test
    void aResetClearsTasksAndRestartsTheTaskIds() {
        execute(new Caller("P009", Role.PARENT),
                "{\"student_id\":\"ST009\",\"reason\":\"mentor_change\",\"summary\":\"x\"}");

        runtimeStates.reset();

        assertTrue(dataStore.tasks().isEmpty());
        TaskPayload next = execute(new Caller("P009", Role.PARENT),
                "{\"student_id\":\"ST009\",\"reason\":\"mentor_change\",\"summary\":\"y\"}");
        assertEquals("T-0001", next.task().taskId());
    }

    @Test
    void aReasonWithQuotesAndNewlinesStillProducesOneValidJsonLine() throws Exception {
        execute(new Caller("P009", Role.PARENT),
                "{\"student_id\":\"ST009\",\"reason\":\"mentor_change \\\"urgent\\\"\\nsecond line\","
                        + "\"summary\":\"x\"}");

        List<String> lines = Files.readAllLines(logFile);
        assertEquals(1, lines.size());
        JsonNode entry = jsonMapper.readTree(lines.get(0));
        assertEquals("escalate_to_coach", entry.get("action").asString());
        assertEquals("mentor_change \"urgent\"\nsecond line", entry.get("reason").asString());
        assertEquals("T-0001", entry.get("task_id").asString());
    }

    @Test
    void aStudentWithoutAnAssignedCoachIsNotFoundRatherThanCreatingAnOrphanTask() {
        SourceDataset source = TestData.sourceDataset();
        List<Student> students = source.students().stream()
                .map(student -> "ST009".equals(student.studentId())
                        ? new Student(student.studentId(), student.name(), student.grade(), null,
                                student.parentIds(), student.status(), student.joinedOn(), student.phone())
                        : student)
                .toList();
        List<Coach> coaches = source.coaches().stream()
                .map(coach -> new Coach(coach.coachId(), coach.name(), coach.email(),
                        coach.studentIds().stream().filter(id -> !"ST009".equals(id)).toList()))
                .toList();
        SourceDataset withoutCoach = new SourceDataset(source.meta(), students, source.parents(),
                coaches, source.sessions(), source.roadmaps(), source.progressLogs(), source.faqs());

        RuntimeStateManager customStates = new RuntimeStateManager();
        DataStore customStore = new DataStore(withoutCoach, customStates);
        EscalateToCoachTool customTool = new EscalateToCoachTool(customStore,
                new AuthorizationService(customStore), new ReferenceClock(customStore.meta()),
                customStates, actionsLog);

        // The parent is still linked to the student, so the refusal is about the missing coach.
        ToolException error = errorFor(() -> customTool.execute(new Caller("P009", Role.PARENT),
                TestData.args("{\"student_id\":\"ST009\",\"reason\":\"mentor_change\",\"summary\":\"x\"}")));

        assertEquals(ErrorCode.NOT_FOUND, error.code());
        assertTrue(customStore.tasks().isEmpty());
        assertTrue(actionsLog.entries().isEmpty());
    }

    private TaskPayload execute(Caller caller, String argsJson) {
        return (TaskPayload) tool.execute(caller, TestData.args(argsJson));
    }

    private static ToolException errorFor(Executable action) {
        return assertThrows(ToolException.class, action);
    }
}
