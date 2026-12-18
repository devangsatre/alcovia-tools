package com.alcovia.tools.state;

import com.alcovia.tools.model.EscalationTask;
import com.alcovia.tools.model.FeedbackEntry;
import com.alcovia.tools.model.Session;
import com.alcovia.tools.service.DataStore;
import com.alcovia.tools.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuntimeStateTest {

    private static final String TIMESTAMP = "2026-12-21T10:00:00+05:30";

    private RuntimeStateManager runtimeStates;
    private DataStore dataStore;

    @BeforeEach
    void setUp() {
        runtimeStates = new RuntimeStateManager();
        dataStore = TestData.dataStore(runtimeStates);
    }

    @Test
    void aSessionOverrideIsVisibleThroughTheDataStoreUntilReset() {
        Session original = dataStore.findSession("S005").orElseThrow();
        runtimeStates.current().overrideSession(withStart(original, "2026-12-28T17:30:00+05:30"));

        assertEquals("2026-12-28T17:30:00+05:30", dataStore.findSession("S005").orElseThrow().start());
        assertEquals("2026-12-28T17:30:00+05:30", sessionStartOf(dataStore, "ST014", "S005"));
        assertEquals(68, dataStore.sessions().size());

        runtimeStates.reset();

        assertEquals(original.start(), dataStore.findSession("S005").orElseThrow().start());
        assertEquals(original, dataStore.findSession("S005").orElseThrow());
    }

    @Test
    void taskAndFeedbackIdsAreSequentialAndClearedOnReset() {
        EscalationTask first = runtimeStates.current()
                .createTask("ST009", "C02", "mentor_change", "summary", TIMESTAMP);
        EscalationTask second = runtimeStates.current()
                .createTask("ST010", "C03", "other", "summary", TIMESTAMP);
        FeedbackEntry feedback = runtimeStates.current().createFeedback("ST010", "text", TIMESTAMP);

        assertEquals("T-0001", first.taskId());
        assertEquals("T-0002", second.taskId());
        assertEquals("FB-0001", feedback.feedbackId());
        assertEquals(2, dataStore.tasks().size());
        assertEquals(1, dataStore.feedbacks().size());

        runtimeStates.reset();

        assertTrue(dataStore.tasks().isEmpty());
        assertTrue(dataStore.feedbacks().isEmpty());
        assertEquals("T-0001", runtimeStates.current()
                .createTask("ST009", "C02", "mentor_change", "summary", TIMESTAMP).taskId());
        assertEquals("FB-0001", runtimeStates.current()
                .createFeedback("ST010", "text", TIMESTAMP).feedbackId());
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

    private static String sessionStartOf(DataStore store, String studentId, String sessionId) {
        return store.sessionsFor(studentId).stream()
                .filter(session -> sessionId.equals(session.sessionId()))
                .findFirst()
                .orElseThrow()
                .start();
    }
}
