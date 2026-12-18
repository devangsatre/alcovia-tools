package com.alcovia.tools.tool.impl;

import com.alcovia.tools.auth.AuthorizationService;
import com.alcovia.tools.dto.response.FeedbackPayload;
import com.alcovia.tools.dto.view.FeedbackView;
import com.alcovia.tools.error.ErrorCode;
import com.alcovia.tools.error.ToolException;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.FeedbackEntry;
import com.alcovia.tools.model.Role;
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

class LogFeedbackToolTest {

    private static final String TEXT =
            "The last workshop was too fast. I could not finish the exercise.";

    @TempDir
    Path tempDir;

    private RuntimeStateManager runtimeStates;
    private DataStore dataStore;
    private ActionsLog actionsLog;
    private LogFeedbackTool tool;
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
        tool = new LogFeedbackTool(dataStore, authorization, clock, runtimeStates, actionsLog);
    }

    @Test
    void theSampleTeenFeedbackIsStoredWithTheReferenceTimestamp() {
        FeedbackPayload payload = execute(new Caller("ST010", Role.TEEN),
                "{\"student_id\":\"ST010\",\"text\":\"" + TEXT + "\"}");

        FeedbackView view = payload.feedback();
        assertEquals("FB-0001", view.feedbackId());
        assertEquals("ST010", view.studentId());

        List<FeedbackEntry> feedbacks = dataStore.feedbacks();
        assertEquals(1, feedbacks.size());
        FeedbackEntry stored = feedbacks.get(0);
        assertEquals("FB-0001", stored.feedbackId());
        assertEquals("ST010", stored.studentId());
        assertEquals(TEXT, stored.text());
        assertEquals("2026-12-21T10:00:00+05:30", stored.createdAt());
    }

    @Test
    void aParentAndTheAssignedCoachCanLogFeedbackForTheStudent() {
        FeedbackPayload byParent = execute(new Caller("P010", Role.PARENT),
                "{\"student_id\":\"ST010\",\"text\":\"The app crashed once.\"}");
        assertEquals("FB-0001", byParent.feedback().feedbackId());

        FeedbackPayload byCoach = execute(new Caller("C03", Role.COACH),
                "{\"student_id\":\"ST010\",\"text\":\"Workshop pacing was off.\"}");
        assertEquals("FB-0002", byCoach.feedback().feedbackId());
        assertEquals(2, dataStore.feedbacks().size());
    }

    @Test
    void anUnrelatedParentTeenOrUnassignedCoachIsRefused() {
        String args = "{\"student_id\":\"ST010\",\"text\":\"x\"}";

        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("P001", Role.PARENT), args)).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("ST001", Role.TEEN), args)).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("C01", Role.COACH), args)).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("C99", Role.COACH), args)).code());

        assertTrue(dataStore.feedbacks().isEmpty());
        assertFalse(Files.exists(logFile));
    }

    @Test
    void anUnknownStudentIsNotFound() {
        assertEquals(ErrorCode.NOT_FOUND, errorFor(() -> execute(new Caller("ST010", Role.TEEN),
                "{\"student_id\":\"ST999\",\"text\":\"x\"}")).code());
    }

    @Test
    void missingOrBlankArgumentsAreInvalidRequests() {
        Caller teen = new Caller("ST010", Role.TEEN);

        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen, "{}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen,
                "{\"student_id\":\"ST010\"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen,
                "{\"text\":\"x\"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen,
                "{\"student_id\":\"ST010\",\"text\":\"   \"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen,
                "{\"student_id\":\"ST010\",\"text\":\"x\",\"extra\":true}")).code());

        assertTrue(dataStore.feedbacks().isEmpty());
        assertFalse(Files.exists(logFile));
    }

    @Test
    void aSuccessfulLogFeedbackAppendsOneJsonLineToTheLog() throws Exception {
        execute(new Caller("ST010", Role.TEEN),
                "{\"student_id\":\"ST010\",\"text\":\"" + TEXT + "\"}");

        List<String> lines = Files.readAllLines(logFile);
        assertEquals(1, lines.size());
        JsonNode entry = jsonMapper.readTree(lines.get(0));
        assertEquals("log_feedback", entry.get("action").asString());
        assertEquals("ST010", entry.get("caller_id").asString());
        assertEquals("teen", entry.get("caller_role").asString());
        assertEquals("ST010", entry.get("student_id").asString());
        assertEquals("FB-0001", entry.get("feedback_id").asString());
        assertEquals("2026-12-21T10:00:00+05:30", entry.get("timestamp").asString());
    }

    @Test
    void aFailedLogFeedbackDoesNotConsumeAFeedbackIdOrWriteToTheLog() {
        assertThrows(ToolException.class, () -> execute(new Caller("P001", Role.PARENT),
                "{\"student_id\":\"ST010\",\"text\":\"x\"}"));

        FeedbackPayload next = execute(new Caller("ST010", Role.TEEN),
                "{\"student_id\":\"ST010\",\"text\":\"y\"}");
        assertEquals("FB-0001", next.feedback().feedbackId());
        assertEquals(1, actionsLog.entries().size());
    }

    @Test
    void aResetClearsFeedbackAndRestartsTheFeedbackIds() {
        execute(new Caller("ST010", Role.TEEN),
                "{\"student_id\":\"ST010\",\"text\":\"x\"}");

        runtimeStates.reset();

        assertTrue(dataStore.feedbacks().isEmpty());
        FeedbackPayload next = execute(new Caller("ST010", Role.TEEN),
                "{\"student_id\":\"ST010\",\"text\":\"y\"}");
        assertEquals("FB-0001", next.feedback().feedbackId());
    }

    @Test
    void edgeWhitespaceIsTrimmedAndTheRestOfTheTextIsStoredAsGiven() {
        execute(new Caller("ST010", Role.TEEN),
                "{\"student_id\":\"ST010\",\"text\":\"   too fast\\n  on the last lap   \"}");

        FeedbackEntry stored = dataStore.feedbacks().get(0);
        assertEquals("too fast\n  on the last lap", stored.text());
    }

    private FeedbackPayload execute(Caller caller, String argsJson) {
        return (FeedbackPayload) tool.execute(caller, TestData.args(argsJson));
    }

    private static ToolException errorFor(Executable action) {
        return assertThrows(ToolException.class, action);
    }
}
