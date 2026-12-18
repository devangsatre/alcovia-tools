package com.alcovia.tools.tool.impl;

import com.alcovia.tools.auth.AuthorizationService;
import com.alcovia.tools.dto.response.SessionPayload;
import com.alcovia.tools.dto.view.SessionView;
import com.alcovia.tools.error.ErrorCode;
import com.alcovia.tools.error.ToolException;
import com.alcovia.tools.model.Caller;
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

class RescheduleSessionToolTest {

    private static final String S005_MOVED_TO = "2026-12-28T17:30:00+05:30";

    @TempDir
    Path tempDir;

    private RuntimeStateManager runtimeStates;
    private DataStore dataStore;
    private ActionsLog actionsLog;
    private RescheduleSessionTool tool;
    private ListSessionsTool listSessions;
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
        tool = new RescheduleSessionTool(dataStore, authorization, clock, runtimeStates, actionsLog);
        listSessions = new ListSessionsTool(dataStore, authorization, clock);
    }

    @Test
    void theSampleParentRescheduleMovesTheSessionAndReturnsTheNewTime() {
        SessionPayload payload = execute(new Caller("P014", Role.PARENT),
                "{\"session_id\":\"S005\",\"new_datetime\":\"" + S005_MOVED_TO + "\"}");

        SessionView view = payload.session();
        assertEquals("S005", view.sessionId());
        assertEquals("ST014", view.studentId());
        assertEquals("mentor_1on1", view.type());
        assertEquals("Nikhil Desai", view.mentorName());
        assertEquals(S005_MOVED_TO, view.start());
        assertEquals(45, view.durationMin());
        assertEquals("scheduled", view.status());
        assertEquals(null, view.summary());

        assertEquals(S005_MOVED_TO, dataStore.findSession("S005").orElseThrow().start());
    }

    @Test
    void aRescheduledSessionShowsItsNewTimeInListSessions() {
        execute(new Caller("P014", Role.PARENT),
                "{\"session_id\":\"S005\",\"new_datetime\":\"" + S005_MOVED_TO + "\"}");

        com.alcovia.tools.dto.response.SessionsPayload sessions =
                (com.alcovia.tools.dto.response.SessionsPayload) listSessions.execute(
                        new Caller("ST014", Role.TEEN),
                        TestData.args("{\"student_id\":\"ST014\",\"status\":\"upcoming\"}"));

        SessionView moved = sessions.sessions().stream()
                .filter(session -> "S005".equals(session.sessionId()))
                .findFirst()
                .orElseThrow();
        assertEquals(S005_MOVED_TO, moved.start());
    }

    @Test
    void aTeenCanRescheduleTheirOwnSessionAndTheAssignedCoachCanToo() {
        SessionPayload byTeen = execute(new Caller("ST001", Role.TEEN),
                "{\"session_id\":\"S001\",\"new_datetime\":\"2026-12-30T18:00:00+05:30\"}");
        assertEquals("2026-12-30T18:00:00+05:30", byTeen.session().start());

        // ST014 is one of C02's students.
        SessionPayload byCoach = execute(new Caller("C02", Role.COACH),
                "{\"session_id\":\"S005\",\"new_datetime\":\"" + S005_MOVED_TO + "\"}");
        assertEquals("ST014", byCoach.session().studentId());
    }

    @Test
    void anUnrelatedParentTeenOrUnassignedCoachCannotMoveTheSession() {
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("P001", Role.PARENT),
                "{\"session_id\":\"S005\",\"new_datetime\":\"" + S005_MOVED_TO + "\"}")).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("ST001", Role.TEEN),
                "{\"session_id\":\"S005\",\"new_datetime\":\"" + S005_MOVED_TO + "\"}")).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("C01", Role.COACH),
                "{\"session_id\":\"S005\",\"new_datetime\":\"" + S005_MOVED_TO + "\"}")).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("C99", Role.COACH),
                "{\"session_id\":\"S005\",\"new_datetime\":\"" + S005_MOVED_TO + "\"}")).code());

        // The refused calls changed nothing and were not logged.
        assertEquals("2026-12-29T16:30:00+05:30", dataStore.findSession("S005").orElseThrow().start());
        assertFalse(Files.exists(logFile));
    }

    @Test
    void anUnknownSessionIsNotFound() {
        assertEquals(ErrorCode.NOT_FOUND, errorFor(() -> execute(new Caller("P001", Role.PARENT),
                "{\"session_id\":\"S999\",\"new_datetime\":\"" + S005_MOVED_TO + "\"}")).code());
    }

    @Test
    void missingOrMalformedArgumentsAreInvalidRequests() {
        Caller parent = new Caller("P014", Role.PARENT);

        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(parent, "{}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(parent,
                "{\"session_id\":\"S005\"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(parent,
                "{\"new_datetime\":\"" + S005_MOVED_TO + "\"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(parent,
                "{\"session_id\":\"  \",\"new_datetime\":\"" + S005_MOVED_TO + "\"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(parent,
                "{\"session_id\":\"S005\",\"new_datetime\":\"tomorrow\"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(parent,
                "{\"session_id\":\"S005\",\"new_datetime\":\"2026-12-28T17:30:00+05:30\",\"extra\":1}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(parent,
                "{\"session_id\":\"S005\",\"new_datetime\":5}")).code());
    }

    @Test
    void aDateWithoutATimeOrOffsetNeedsClarification() {
        Caller parent = new Caller("P014", Role.PARENT);

        assertEquals(ErrorCode.NEEDS_CLARIFICATION, errorFor(() -> execute(parent,
                "{\"session_id\":\"S005\",\"new_datetime\":\"2026-12-28\"}")).code());
        assertEquals(ErrorCode.NEEDS_CLARIFICATION, errorFor(() -> execute(parent,
                "{\"session_id\":\"S005\",\"new_datetime\":\"2026-12-28T17:30:00\"}")).code());
    }

    @Test
    void aNewTimeBeforeTheReferenceClockIsRefused() {
        Caller parent = new Caller("P014", Role.PARENT);

        // The reference time is 2026-12-21T10:00:00+05:30.
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(parent,
                "{\"session_id\":\"S005\",\"new_datetime\":\"2026-12-21T09:59:59+05:30\"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(parent,
                "{\"session_id\":\"S005\",\"new_datetime\":\"2026-12-21T04:00:00Z\"}")).code());

        // 2026-12-21T04:30:00Z is 10:00:00 in the assignment timezone: exactly "now".
        SessionPayload atNow = execute(parent,
                "{\"session_id\":\"S005\",\"new_datetime\":\"2026-12-21T04:30:00Z\"}");
        assertEquals("2026-12-21T04:30:00Z", atNow.session().start());
    }

    @Test
    void aSuccessfulRescheduleAppendsOneJsonLineWithTheActionAndIdentifiers() throws Exception {
        execute(new Caller("P014", Role.PARENT),
                "{\"session_id\":\"S005\",\"new_datetime\":\"" + S005_MOVED_TO + "\"}");

        List<String> lines = Files.readAllLines(logFile);
        assertEquals(1, lines.size());
        JsonNode entry = jsonMapper.readTree(lines.get(0));
        assertEquals("reschedule_session", entry.get("action").asString());
        assertEquals("P014", entry.get("caller_id").asString());
        assertEquals("parent", entry.get("caller_role").asString());
        assertEquals("S005", entry.get("session_id").asString());
        assertEquals("ST014", entry.get("student_id").asString());
        assertEquals(S005_MOVED_TO, entry.get("new_datetime").asString());
        assertEquals("2026-12-21T10:00:00+05:30", entry.get("timestamp").asString());
    }

    @Test
    void aFailedRescheduleWritesNothingToTheLog() {
        assertThrows(ToolException.class, () -> execute(new Caller("P001", Role.PARENT),
                "{\"session_id\":\"S005\",\"new_datetime\":\"" + S005_MOVED_TO + "\"}"));
        assertThrows(ToolException.class, () -> execute(new Caller("P014", Role.PARENT),
                "{\"session_id\":\"S005\",\"new_datetime\":\"soon\"}"));

        assertFalse(Files.exists(logFile));
        assertTrue(actionsLog.entries().isEmpty());
    }

    @Test
    void theSourceDatasetIsNeverChangedAndAResetRestoresTheOriginalTime() {
        String originalStart = TestData.sourceDataset().findSession("S005").orElseThrow().start();
        execute(new Caller("P014", Role.PARENT),
                "{\"session_id\":\"S005\",\"new_datetime\":\"" + S005_MOVED_TO + "\"}");

        assertEquals(originalStart, TestData.sourceDataset().findSession("S005").orElseThrow().start());
        assertEquals(S005_MOVED_TO, dataStore.findSession("S005").orElseThrow().start());

        runtimeStates.reset();

        assertEquals(originalStart, dataStore.findSession("S005").orElseThrow().start());
    }

    @Test
    void aRefusedRescheduleNamesTheSessionButNotTheStudentItBelongsTo() {
        // S005 belongs to ST014. An unrelated parent supplied only the session id, so the
        // refusal must not tell them whose session it is.
        ToolException error = errorFor(() -> execute(new Caller("P001", Role.PARENT),
                "{\"session_id\":\"S005\",\"new_datetime\":\"" + S005_MOVED_TO + "\"}"));

        assertEquals(ErrorCode.FORBIDDEN, error.code());
        assertTrue(error.getMessage().contains("S005"));
        assertFalse(error.getMessage().contains("ST014"));
    }

    @Test
    void reschedulingTheSameSessionTwiceKeepsOnlyTheLatestTime() {
        Caller parent = new Caller("P014", Role.PARENT);
        execute(parent, "{\"session_id\":\"S005\",\"new_datetime\":\"" + S005_MOVED_TO + "\"}");

        SessionPayload second = execute(parent,
                "{\"session_id\":\"S005\",\"new_datetime\":\"2027-01-04T16:00:00+05:30\"}");

        assertEquals("2027-01-04T16:00:00+05:30", second.session().start());
        assertEquals("2027-01-04T16:00:00+05:30", dataStore.findSession("S005").orElseThrow().start());
        assertEquals(1, dataStore.sessions().stream()
                .filter(session -> "S005".equals(session.sessionId()))
                .count());
        assertEquals(2, actionsLog.entries().size());
    }

    private SessionPayload execute(Caller caller, String argsJson) {
        return (SessionPayload) tool.execute(caller, TestData.args(argsJson));
    }

    private static ToolException errorFor(Executable action) {
        return assertThrows(ToolException.class, action);
    }
}
