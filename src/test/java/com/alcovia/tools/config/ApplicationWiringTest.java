package com.alcovia.tools.config;

import com.alcovia.tools.auth.AuthorizationService;
import com.alcovia.tools.controller.InternalStateController;
import com.alcovia.tools.dto.ToolResponse;
import com.alcovia.tools.dto.response.StateResetPayload;
import com.alcovia.tools.dto.view.StudentView;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.Role;
import com.alcovia.tools.model.Session;
import com.alcovia.tools.service.DataStore;
import com.alcovia.tools.service.ReferenceClock;
import com.alcovia.tools.state.RuntimeStateManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class ApplicationWiringTest {

    @Autowired
    private DataStore dataStore;

    @Autowired
    private ReferenceClock referenceClock;

    @Autowired
    private AuthorizationService authorizationService;

    @Autowired
    private RuntimeStateManager runtimeStateManager;

    @Autowired
    private InternalStateController internalStateController;

    @Autowired
    private JsonMapper jsonMapper;

    @Test
    void loadsTheDatasetsAndTheAssignmentClockAtStartup() {
        assertEquals(15, dataStore.students().size());
        assertEquals(OffsetDateTime.parse("2026-12-21T10:00:00+05:30"), referenceClock.now());
    }

    @Test
    void theSpringJsonMapperUsesTheSameSnakeCaseConventionAsTheDatasetFiles() {
        StudentView view = StudentView.from(dataStore.findStudent("ST001").orElseThrow());

        String json = jsonMapper.writeValueAsString(view);

        assertTrue(json.contains("\"student_id\":\"ST001\""));
        assertTrue(json.contains("\"coach_id\":\"C01\""));
        assertFalse(json.contains("phone"));
    }

    @Test
    void authorizationUsesTheLoadedRelationships() {
        assertTrue(authorizationService.canAccessStudent(new Caller("P001", Role.PARENT), "ST001"));
        assertFalse(authorizationService.canAccessStudent(new Caller("P001", Role.PARENT), "ST002"));
    }

    @Test
    void theResetEndpointDiscardsRuntimeState() {
        Session original = dataStore.findSession("S001").orElseThrow();
        runtimeStateManager.current()
                .createTask("ST001", "C01", "mentor_change", "summary", referenceClock.timestamp());
        runtimeStateManager.current().overrideSession(new Session(
                original.sessionId(), original.studentId(), original.mentorId(), original.mentorName(),
                original.type(), "2027-02-01T10:00:00+05:30", original.durationMin(), original.status(),
                original.internalNote(), original.summaryForFamily()));
        assertEquals(1, dataStore.tasks().size());

        ToolResponse<StateResetPayload> response = internalStateController.reset();

        assertTrue(response.ok());
        assertTrue(dataStore.tasks().isEmpty());
        assertEquals(original.start(), dataStore.findSession("S001").orElseThrow().start());
    }
}
