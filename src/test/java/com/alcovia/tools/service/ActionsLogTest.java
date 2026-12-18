package com.alcovia.tools.service;

import com.alcovia.tools.auth.AuthorizationService;
import com.alcovia.tools.model.ActionLogEntry;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.EscalationTask;
import com.alcovia.tools.model.Role;
import com.alcovia.tools.model.Session;
import com.alcovia.tools.state.RuntimeStateManager;
import com.alcovia.tools.support.TestData;
import com.alcovia.tools.tool.impl.EscalateToCoachTool;
import com.alcovia.tools.tool.impl.LogFeedbackTool;
import com.alcovia.tools.tool.impl.RescheduleSessionTool;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActionsLogTest {

    @TempDir
    Path tempDir;

    private JsonMapper jsonMapper;
    private Path logFile;
    private ActionsLog log;

    @BeforeEach
    void setUp() {
        jsonMapper = TestData.jsonMapper();
        logFile = tempDir.resolve("actions_log.jsonl");
        log = new ActionsLog(logFile.toString(), jsonMapper);
    }

    @Test
    void entriesAreAppendedAsOneJsonObjectPerLineOldestFirst() throws Exception {
        Caller parent = new Caller("P014", Role.PARENT);
        Session moved = TestData.sourceDataset().findSession("S005").orElseThrow();
        log.append(ActionLogEntry.rescheduleSession(
                "2026-12-21T10:00:00+05:30", parent, moved, "2026-12-28T17:30:00+05:30"));
        log.append(ActionLogEntry.escalation(
                "2026-12-21T10:00:00+05:30",
                new Caller("P009", Role.PARENT),
                new EscalationTask("T-0001", "ST009", "C02", "mentor_change", "summary", "ts")));

        List<String> lines = Files.readAllLines(logFile);
        assertEquals(2, lines.size());
        JsonNode first = jsonMapper.readTree(lines.get(0));
        JsonNode second = jsonMapper.readTree(lines.get(1));
        assertEquals("reschedule_session", first.get("action").asString());
        assertEquals("S005", first.get("session_id").asString());
        assertEquals("2026-12-28T17:30:00+05:30", first.get("new_datetime").asString());
        assertEquals("escalate_to_coach", second.get("action").asString());
        assertEquals("ST009", second.get("student_id").asString());
        assertEquals(2, log.entries().size());
    }

    @Test
    void clearEmptiesTheFileAndAMissingFileStaysMissing() throws Exception {
        log.append(ActionLogEntry.feedback(
                "2026-12-21T10:00:00+05:30",
                new Caller("ST010", Role.TEEN),
                new com.alcovia.tools.model.FeedbackEntry("FB-0001", "ST010", "text", "ts")));
        assertEquals(1, Files.readAllLines(logFile).size());

        log.clear();

        assertTrue(Files.exists(logFile));
        assertTrue(Files.readAllLines(logFile).isEmpty());
        assertTrue(log.entries().isEmpty());

        Path missing = tempDir.resolve("never-created.jsonl");
        new ActionsLog(missing.toString(), jsonMapper).clear();
        assertFalse(Files.exists(missing));
    }

    @Test
    void anUnwritableLogPathThrowsAndCreatesNothing() {
        // A directory cannot be opened as a file to append to.
        Path directoryAsFile = tempDir.resolve("blocked");
        assertTrue(directoryAsFile.toFile().mkdir());
        ActionsLog blocked = new ActionsLog(directoryAsFile.toString(), jsonMapper);

        assertThrows(UncheckedIOException.class, () -> blocked.append(ActionLogEntry.feedback(
                "2026-12-21T10:00:00+05:30",
                new Caller("ST010", Role.TEEN),
                new com.alcovia.tools.model.FeedbackEntry("FB-0001", "ST010", "text", "ts"))));
        assertTrue(Files.isDirectory(directoryAsFile));
    }

    @Test
    void aLogWriteFailureLeavesNoRuntimeChangeBehind() {
        Path directoryAsFile = tempDir.resolve("blocked");
        assertTrue(directoryAsFile.toFile().mkdir());
        ActionsLog blocked = new ActionsLog(directoryAsFile.toString(), jsonMapper);

        RuntimeStateManager runtimeStates = new RuntimeStateManager();
        DataStore dataStore = TestData.dataStore(runtimeStates);
        AuthorizationService authorization = new AuthorizationService(dataStore);
        ReferenceClock clock = new ReferenceClock(dataStore.meta());

        EscalateToCoachTool escalate =
                new EscalateToCoachTool(dataStore, authorization, clock, runtimeStates, blocked);
        LogFeedbackTool feedback =
                new LogFeedbackTool(dataStore, authorization, clock, runtimeStates, blocked);
        RescheduleSessionTool reschedule =
                new RescheduleSessionTool(dataStore, authorization, clock, runtimeStates, blocked);

        assertThrows(UncheckedIOException.class, () -> escalate.execute(
                new Caller("P009", Role.PARENT),
                TestData.args("{\"student_id\":\"ST009\",\"reason\":\"mentor_change\",\"summary\":\"x\"}")));
        assertThrows(UncheckedIOException.class, () -> feedback.execute(
                new Caller("ST010", Role.TEEN),
                TestData.args("{\"student_id\":\"ST010\",\"text\":\"x\"}")));
        assertThrows(UncheckedIOException.class, () -> reschedule.execute(
                new Caller("P014", Role.PARENT),
                TestData.args("{\"session_id\":\"S005\",\"new_datetime\":\"2026-12-28T17:30:00+05:30\"}")));

        assertTrue(dataStore.tasks().isEmpty());
        assertTrue(dataStore.feedbacks().isEmpty());
        assertEquals("2026-12-29T16:30:00+05:30", dataStore.findSession("S005").orElseThrow().start());

        // The id sequences were not consumed by the failed actions.
        assertEquals("T-0001", runtimeStates.current()
                .createTask("ST009", "C02", "mentor_change", "x", clock.timestamp()).taskId());
        assertEquals("FB-0001", runtimeStates.current()
                .createFeedback("ST010", "x", clock.timestamp()).feedbackId());
    }
}
