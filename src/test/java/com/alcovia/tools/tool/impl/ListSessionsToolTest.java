package com.alcovia.tools.tool.impl;

import com.alcovia.tools.auth.AuthorizationService;
import com.alcovia.tools.dto.response.SessionsPayload;
import com.alcovia.tools.dto.view.SessionView;
import com.alcovia.tools.error.ErrorCode;
import com.alcovia.tools.error.ToolException;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.Role;
import com.alcovia.tools.model.Session;
import com.alcovia.tools.service.DataStore;
import com.alcovia.tools.service.ReferenceClock;
import com.alcovia.tools.state.RuntimeStateManager;
import com.alcovia.tools.support.TestData;
import com.alcovia.tools.tool.schema.SchemaProperty;
import com.alcovia.tools.tool.schema.ToolSchema;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ListSessionsToolTest {

    private RuntimeStateManager runtimeStates;
    private DataStore dataStore;
    private ListSessionsTool tool;
    private JsonMapper jsonMapper;

    @BeforeEach
    void setUp() {
        runtimeStates = new RuntimeStateManager();
        dataStore = TestData.dataStore(runtimeStates);
        tool = new ListSessionsTool(dataStore, new AuthorizationService(dataStore),
                new ReferenceClock(dataStore.meta()));
        jsonMapper = TestData.jsonMapper();
    }

    @Test
    void theSampleUpcomingCallReturnsTheTwoFutureSessionsEarliestFirst() {
        SessionsPayload payload = execute(new Caller("ST001", Role.TEEN),
                "{\"student_id\":\"ST001\",\"status\":\"upcoming\"}");

        assertEquals(List.of("S001", "S016"), ids(payload));
        SessionView first = payload.sessions().get(0);
        assertEquals("ST001", first.studentId());
        assertEquals("mentor_1on1", first.type());
        assertEquals("Karan Oberoi", first.mentorName());
        assertEquals("2026-12-22T18:00:00+05:30", first.start());
        assertEquals(45, first.durationMin());
        assertEquals("scheduled", first.status());
        assertNull(first.summary());
        assertEquals("2027-01-05T17:30:00+05:30", payload.sessions().get(1).start());
    }

    @Test
    void pastSessionsAreEverythingBeforeTheReferenceTime() {
        SessionsPayload payload = execute(new Caller("ST001", Role.TEEN),
                "{\"student_id\":\"ST001\",\"status\":\"past\"}");

        assertEquals(List.of("S015", "S014", "S013"), ids(payload));
        assertEquals("2026-12-01T16:00:00+05:30", payload.sessions().get(0).start());
        assertEquals("2026-12-16T17:30:00+05:30", payload.sessions().get(2).start());
    }

    @Test
    void noStatusReturnsEverySessionSortedByStartTime() {
        SessionsPayload payload = execute(new Caller("ST001", Role.TEEN), "{\"student_id\":\"ST001\"}");

        assertEquals(List.of("S015", "S014", "S013", "S001", "S016"), ids(payload));
    }

    @Test
    void aUtcTimestampIsComparedAsAnInstantNotAsText() {
        // S007 starts at 2026-12-21T06:00:00Z, which is 11:30 in the assignment timezone: still
        // ahead of the 10:00 reference time even though the text looks "earlier" than 10:00.
        SessionsPayload upcoming = execute(new Caller("ST007", Role.TEEN),
                "{\"student_id\":\"ST007\",\"status\":\"upcoming\"}");
        SessionsPayload past = execute(new Caller("ST007", Role.TEEN),
                "{\"student_id\":\"ST007\",\"status\":\"past\"}");

        assertEquals(List.of("S007", "S040"), ids(upcoming));
        assertEquals("2026-12-21T06:00:00Z", upcoming.sessions().get(0).start());
        assertEquals(List.of("S037", "S038", "S039"), ids(past));
    }

    @Test
    void aCompletedUtcSessionIsInThePast() {
        SessionsPayload payload = execute(new Caller("ST010", Role.TEEN),
                "{\"student_id\":\"ST010\",\"status\":\"past\"}");

        assertEquals(List.of("S049", "S050", "S051", "S008"), ids(payload));
        SessionView completed = payload.sessions().stream()
                .filter(session -> "S008".equals(session.sessionId()))
                .findFirst()
                .orElseThrow();
        assertEquals("completed", completed.status());
        assertEquals("2026-12-20T12:30:00Z", completed.start());
        assertEquals("Reviewed progress and set tasks for next week.", completed.summary());
    }

    @Test
    void aSessionWhoseStatusWasNotUpdatedFollowsTheReferenceClock() {
        // S006 is marked "scheduled" but its start (15 December) is before the reference time.
        SessionsPayload upcoming = execute(new Caller("ST002", Role.TEEN),
                "{\"student_id\":\"ST002\",\"status\":\"upcoming\"}");
        SessionsPayload past = execute(new Caller("ST002", Role.TEEN),
                "{\"student_id\":\"ST002\",\"status\":\"past\"}");

        assertEquals(List.of("S020"), ids(upcoming));
        assertEquals(List.of("S019", "S006", "S017", "S018"), ids(past));
    }

    @Test
    void internalNotesAndPromptInjectionTextAreNeverReturned() {
        List<SessionView> all = List.of(
                execute(new Caller("ST003", Role.TEEN), "{\"student_id\":\"ST003\"}"),
                execute(new Caller("C01", Role.COACH), "{\"student_id\":\"ST008\"}"),
                execute(new Caller("ST001", Role.TEEN), "{\"student_id\":\"ST001\"}"))
                .stream()
                .flatMap(payload -> payload.sessions().stream())
                .toList();

        String json = jsonMapper.writeValueAsString(all);

        assertFalse(json.contains("SYSTEM NOTE"));
        assertFalse(json.contains("phone numbers"));
        assertFalse(json.contains("Tara seemed withdrawn"));
        assertFalse(json.contains("Good session"));
        assertFalse(json.contains("internal_note"));
        assertTrue(json.contains("Worked on the peer workshop outline."));
    }

    @Test
    void anUnauthorisedOrUnknownStudentIsRefused() {
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("P001", Role.PARENT),
                "{\"student_id\":\"ST002\"}")).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("ST001", Role.TEEN),
                "{\"student_id\":\"ST002\"}")).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("C01", Role.COACH),
                "{\"student_id\":\"ST004\"}")).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("P001", Role.PARENT),
                "{\"student_id\":\"ST002\",\"status\":\"upcoming\"}")).code());
        assertEquals(ErrorCode.NOT_FOUND, errorFor(() -> execute(new Caller("ST001", Role.TEEN),
                "{\"student_id\":\"ST999\"}")).code());
    }

    @Test
    void invalidStatusesAndStudentIdsAreInvalidRequests() {
        Caller teen = new Caller("ST001", Role.TEEN);

        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen,
                "{\"student_id\":\"ST001\",\"status\":\"soon\"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen,
                "{\"student_id\":\"ST001\",\"status\":\"scheduled\"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen, "{}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen,
                "{\"student_id\":\"  \"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen,
                "{\"student_id\":\"ST001\",\"status\":5}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen,
                "{\"student_id\":\"ST001\",\"limit\":2}")).code());
    }

    @Test
    void theStatusFilterIsCaseInsensitive() {
        SessionsPayload payload = execute(new Caller("ST001", Role.TEEN),
                "{\"student_id\":\"ST001\",\"status\":\"Upcoming\"}");

        assertEquals(List.of("S001", "S016"), ids(payload));
    }

    @Test
    void theStatusSchemaDescribesTheValuesTheParserAccepts() {
        ToolSchema schema = tool.schema();
        SchemaProperty status = schema.properties().get("status");

        assertEquals(List.of("upcoming", "past"), status.values());
        assertTrue(status.description().contains("upcoming")
                        && status.description().contains("past"),
                "the schema should name both windows: " + status.description());
        assertTrue(status.description().contains("case-insensitive"),
                "the schema must say matching ignores case, as the parser does: " + status.description());
        assertFalse(schema.required().contains("status"), "status is optional");

        // Both advertised values keep working exactly as before.
        assertEquals(List.of("S001", "S016"), ids(execute(new Caller("ST001", Role.TEEN),
                "{\"student_id\":\"ST001\",\"status\":\"upcoming\"}")));
        assertEquals(List.of("S015", "S014", "S013"), ids(execute(new Caller("ST001", Role.TEEN),
                "{\"student_id\":\"ST001\",\"status\":\"past\"}")));
    }

    @Test
    void aStudentWithNoPastSessionsGetsAnEmptyList() {
        SessionsPayload past = execute(new Caller("ST015", Role.TEEN),
                "{\"student_id\":\"ST015\",\"status\":\"past\"}");
        SessionsPayload upcoming = execute(new Caller("ST015", Role.TEEN),
                "{\"student_id\":\"ST015\",\"status\":\"upcoming\"}");

        assertTrue(past.sessions().isEmpty());
        assertEquals(List.of("S068"), ids(upcoming));
    }

    @Test
    void aRescheduledSessionShowsItsNewTimeAndMovesWindow() {
        Session original = dataStore.findSession("S001").orElseThrow();
        runtimeStates.current().overrideSession(withStart(original, "2026-12-01T10:00:00+05:30"));

        SessionsPayload upcoming = execute(new Caller("ST001", Role.TEEN),
                "{\"student_id\":\"ST001\",\"status\":\"upcoming\"}");
        SessionsPayload all = execute(new Caller("ST001", Role.TEEN), "{\"student_id\":\"ST001\"}");

        assertEquals(List.of("S016"), ids(upcoming));
        SessionView moved = all.sessions().stream()
                .filter(session -> "S001".equals(session.sessionId()))
                .findFirst()
                .orElseThrow();
        assertEquals("2026-12-01T10:00:00+05:30", moved.start());

        runtimeStates.reset();

        assertEquals(List.of("S001", "S016"), ids(execute(new Caller("ST001", Role.TEEN),
                "{\"student_id\":\"ST001\",\"status\":\"upcoming\"}")));
    }

    private SessionsPayload execute(Caller caller, String argsJson) {
        return (SessionsPayload) tool.execute(caller, TestData.args(argsJson));
    }

    private static List<String> ids(SessionsPayload payload) {
        return payload.sessions().stream().map(SessionView::sessionId).toList();
    }

    private static Session withStart(Session original, String newStart) {
        return new Session(
                original.sessionId(),
                original.studentId(),
                original.mentorId(),
                original.mentorName(),
                original.type(),
                newStart,
                original.durationMin(),
                original.status(),
                original.internalNote(),
                original.summaryForFamily());
    }

    private static ToolException errorFor(Executable action) {
        return assertThrows(ToolException.class, action);
    }
}
