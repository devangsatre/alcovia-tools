package com.alcovia.tools.tool.impl;

import com.alcovia.tools.auth.AuthorizationService;
import com.alcovia.tools.dataset.SourceDataset;
import com.alcovia.tools.dto.response.ProgressPayload;
import com.alcovia.tools.dto.view.ProgressEntryView;
import com.alcovia.tools.error.ErrorCode;
import com.alcovia.tools.error.ToolException;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.ProgressLog;
import com.alcovia.tools.model.Role;
import com.alcovia.tools.service.DataStore;
import com.alcovia.tools.service.ReferenceClock;
import com.alcovia.tools.state.RuntimeStateManager;
import com.alcovia.tools.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GetProgressToolTest {

    private DataStore dataStore;
    private GetProgressTool tool;
    private JsonMapper jsonMapper;

    @BeforeEach
    void setUp() {
        dataStore = TestData.dataStore(new RuntimeStateManager());
        tool = new GetProgressTool(dataStore, new AuthorizationService(dataStore),
                new ReferenceClock(dataStore.meta()));
        jsonMapper = TestData.jsonMapper();
    }

    @Test
    void theSampleCallReturnsTheFourEntriesInDateOrder() {
        ProgressPayload payload = execute(new Caller("P012", Role.PARENT),
                "{\"student_id\":\"ST012\",\"from\":\"2026-11-01\",\"to\":\"2026-12-21\"}");

        assertEquals(List.of(
                new ProgressEntryView("L045", "ST012", "2026-11-06",
                        "Missed the weekly task; rescheduled for next week."),
                new ProgressEntryView("L046", "ST012", "2026-12-05",
                        "Submitted the draft; waiting for mentor feedback."),
                new ProgressEntryView("L047", "ST012", "2026-12-10",
                        "Completed this week's reading and shared notes."),
                new ProgressEntryView("L048", "ST012", "2026-12-17",
                        "Submitted the draft; waiting for mentor feedback.")),
                payload.entries());
    }

    @Test
    void dayMonthYearLogDatesAreFilteredAndReturnedAsIsoDates() {
        ProgressPayload payload = execute(new Caller("ST002", Role.TEEN),
                "{\"student_id\":\"ST002\",\"from\":\"2026-12-01\",\"to\":\"2026-12-21\"}");

        assertEquals(List.of("L005", "L006", "L057"), logIds(payload));
        assertEquals("2026-12-07", payload.entries().get(0).date());
        assertEquals("2026-12-17", payload.entries().get(1).date());
        assertEquals("Updated the project board and closed two tasks.", payload.entries().get(1).text());
    }

    @Test
    void anOpenRangeReturnsEveryEntrySortedByParsedDate() {
        ProgressPayload payload = execute(new Caller("ST002", Role.TEEN), "{\"student_id\":\"ST002\"}");

        assertEquals(List.of("L008", "L007", "L005", "L006", "L057"), logIds(payload));
        assertEquals(List.of("2026-11-16", "2026-11-22", "2026-12-07", "2026-12-17", "2026-12-18"),
                payload.entries().stream().map(ProgressEntryView::date).toList());
    }

    @Test
    void rangeBoundsAreInclusive() {
        Caller parent = new Caller("P012", Role.PARENT);

        assertEquals(List.of("L046", "L047"), logIds(execute(parent,
                "{\"student_id\":\"ST012\",\"from\":\"2026-12-05\",\"to\":\"2026-12-10\"}")));
        assertEquals(List.of("L045"), logIds(execute(parent,
                "{\"student_id\":\"ST012\",\"from\":\"2026-11-06\",\"to\":\"2026-11-06\"}")));
    }

    @Test
    void onlyFromIsALowerBoundWithNoUpperLimit() {
        ProgressPayload payload = execute(new Caller("ST001", Role.TEEN),
                "{\"student_id\":\"ST001\",\"from\":\"2026-11-20\"}");

        assertEquals(List.of("L002", "L004"), logIds(payload));
    }

    @Test
    void aRowStoredWithALowerCaseStudentIdStillBelongsToTheStudent() {
        ProgressPayload payload = execute(new Caller("ST003", Role.TEEN), "{\"student_id\":\"ST003\"}");

        assertEquals(List.of("L010", "L009", "L011", "L012"), logIds(payload));
        assertEquals("2026-11-02", payload.entries().get(0).date());
        assertEquals(List.of("ST003"), payload.entries().stream()
                .map(ProgressEntryView::studentId)
                .distinct()
                .toList());
    }

    @Test
    void aStudentWithoutAnyLogsGetsAnEmptyList() {
        ProgressPayload payload = execute(new Caller("ST015", Role.TEEN), "{\"student_id\":\"ST015\"}");

        assertEquals(List.of(), payload.entries());
    }

    @Test
    void aRangeWithNoEntriesIsAnEmptyListNotAnError() {
        ProgressPayload payload = execute(new Caller("P012", Role.PARENT),
                "{\"student_id\":\"ST012\",\"to\":\"2026-11-05\"}");

        assertEquals(List.of(), payload.entries());
    }

    @Test
    void anUnauthorisedOrUnknownStudentIsRefused() {
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("P001", Role.PARENT),
                "{\"student_id\":\"ST002\"}")).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("ST001", Role.TEEN),
                "{\"student_id\":\"ST002\"}")).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("C01", Role.COACH),
                "{\"student_id\":\"ST004\"}")).code());
        assertEquals(ErrorCode.NOT_FOUND, errorFor(() -> execute(new Caller("ST001", Role.TEEN),
                "{\"student_id\":\"ST999\"}")).code());
    }

    @Test
    void badDatesAndRangesAreInvalidRequests() {
        Caller teen = new Caller("ST001", Role.TEEN);

        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen,
                "{\"student_id\":\"ST001\",\"from\":\"01-12-2026\"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen,
                "{\"student_id\":\"ST001\",\"to\":\"2026-13-01\"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen,
                "{\"student_id\":\"ST001\",\"from\":\"2026-12-10\",\"to\":\"2026-12-01\"}")).code());
    }

    @Test
    void missingStudentIdOrUnknownArgumentsAreInvalidRequests() {
        Caller teen = new Caller("ST001", Role.TEEN);

        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen, "{}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen,
                "{\"student_id\":\"  \"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen,
                "{\"student_id\":\"ST001\",\"status\":\"upcoming\"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen,
                "{\"student_id\":\"ST001\",\"from\":20261201}")).code());
    }

    @Test
    void theInternalLoggedByFieldIsNeverExposed() {
        String json = jsonMapper.writeValueAsString(execute(new Caller("ST001", Role.TEEN),
                "{\"student_id\":\"ST001\"}"));

        assertFalse(json.contains("logged_by"));
        assertFalse(json.contains("\"C01\""));
    }

    @Test
    void entriesAfterTheReferenceDateAreNotReturnedWithoutAnExplicitUpperBound() {
        SourceDataset source = TestData.sourceDataset();
        List<ProgressLog> logs = new ArrayList<>(source.progressLogs());
        logs.add(new ProgressLog("L999", "ST001", "2027-01-05", "Dated after the reference date.", "C01"));
        SourceDataset withFutureRow = new SourceDataset(
                source.meta(), source.students(), source.parents(), source.coaches(),
                source.sessions(), source.roadmaps(), logs, source.faqs());

        RuntimeStateManager runtimeStates = new RuntimeStateManager();
        DataStore customStore = new DataStore(withFutureRow, runtimeStates);
        GetProgressTool customTool = new GetProgressTool(customStore, new AuthorizationService(customStore),
                new ReferenceClock(customStore.meta()));
        Caller teen = new Caller("ST001", Role.TEEN);

        ProgressPayload defaultRange = (ProgressPayload) customTool.execute(teen, TestData.args("{\"student_id\":\"ST001\"}"));
        ProgressPayload explicitFuture = (ProgressPayload) customTool.execute(teen,
                TestData.args("{\"student_id\":\"ST001\",\"to\":\"2027-01-31\"}"));

        assertEquals(List.of("L001", "L003", "L002", "L004"), logIds(defaultRange));
        assertEquals(List.of("L001", "L003", "L002", "L004", "L999"), logIds(explicitFuture));
    }

    @Test
    void aFromDateAfterTheReferenceDateReturnsNoEntries() {
        ProgressPayload payload = execute(new Caller("ST001", Role.TEEN),
                "{\"student_id\":\"ST001\",\"from\":\"2027-01-01\"}");

        assertEquals(List.of(), payload.entries());
    }

    @Test
    void aLogRowWhoseStoredDateCannotBeParsedIsSkippedRatherThanBreakingTheList() {
        SourceDataset source = TestData.sourceDataset();
        List<ProgressLog> logs = new ArrayList<>(source.progressLogs());
        logs.add(new ProgressLog("L998", "ST001", "sometime in November", "Undated row.", "C01"));
        SourceDataset withUndatedRow = new SourceDataset(
                source.meta(), source.students(), source.parents(), source.coaches(),
                source.sessions(), source.roadmaps(), logs, source.faqs());

        RuntimeStateManager runtimeStates = new RuntimeStateManager();
        DataStore customStore = new DataStore(withUndatedRow, runtimeStates);
        GetProgressTool customTool = new GetProgressTool(customStore, new AuthorizationService(customStore),
                new ReferenceClock(customStore.meta()));

        ProgressPayload payload = (ProgressPayload) customTool.execute(new Caller("ST001", Role.TEEN),
                TestData.args("{\"student_id\":\"ST001\"}"));

        assertEquals(List.of("L001", "L003", "L002", "L004"), logIds(payload));
    }

    private ProgressPayload execute(Caller caller, String argsJson) {
        return (ProgressPayload) tool.execute(caller, TestData.args(argsJson));
    }

    private static List<String> logIds(ProgressPayload payload) {
        return payload.entries().stream().map(ProgressEntryView::logId).toList();
    }

    private static ToolException errorFor(Executable action) {
        return assertThrows(ToolException.class, action);
    }
}
