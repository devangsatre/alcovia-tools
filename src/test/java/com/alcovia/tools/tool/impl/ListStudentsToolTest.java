package com.alcovia.tools.tool.impl;

import com.alcovia.tools.auth.AuthorizationService;
import com.alcovia.tools.dto.response.StudentsPayload;
import com.alcovia.tools.dto.view.StudentView;
import com.alcovia.tools.error.ErrorCode;
import com.alcovia.tools.error.ToolException;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.Role;
import com.alcovia.tools.service.DataStore;
import com.alcovia.tools.state.RuntimeStateManager;
import com.alcovia.tools.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ListStudentsToolTest {

    private ListStudentsTool tool;
    private JsonMapper jsonMapper;

    @BeforeEach
    void setUp() {
        RuntimeStateManager runtimeStates = new RuntimeStateManager();
        DataStore dataStore = TestData.dataStore(runtimeStates);
        tool = new ListStudentsTool(dataStore, new AuthorizationService(dataStore));
        jsonMapper = TestData.jsonMapper();
    }

    @Test
    void aTeenSeesOnlyThemselves() {
        StudentsPayload payload = execute(new Caller("ST001", Role.TEEN), "{}");

        assertEquals(1, payload.students().size());
        assertEquals(new StudentView("ST001", "Ishaan Verma", 8, "C01", "active"),
                payload.students().get(0));
    }

    @Test
    void aParentSeesEveryLinkedChild() {
        StudentsPayload payload = execute(new Caller("P004", Role.PARENT), "{}");

        assertEquals(List.of("ST005", "ST006"), ids(payload));
    }

    @Test
    void aCoachSeesTheAssignedStudents() {
        StudentsPayload payload = execute(new Caller("C01", Role.COACH), "{}");

        assertEquals(List.of("ST001", "ST002", "ST005", "ST008", "ST012"), ids(payload));
    }

    @Test
    void theNameFilterIsCaseInsensitiveAndCanOnlyNarrow() {
        Caller parent = new Caller("P004", Role.PARENT);

        assertEquals(List.of("ST005"), ids(execute(parent, "{\"name\":\"kabir\"}")));
        assertEquals(List.of("ST005", "ST006"), ids(execute(parent, "{\"name\":\"SETHI\"}")));
        assertEquals(List.of(), ids(execute(parent, "{\"name\":\"Ishaan\"}")));
    }

    @Test
    void theNameFilterCopesWithUntidyStoredNames() {
        StudentsPayload payload = execute(new Caller("P011", Role.PARENT), "{\"name\":\"Aarav\"}");

        assertEquals(List.of("ST011"), ids(payload));
        assertEquals("aarav khanna", payload.students().get(0).name());
    }

    @Test
    void aBlankNameFilterIsTreatedAsNoFilter() {
        StudentsPayload payload = execute(new Caller("P004", Role.PARENT), "{\"name\":\"   \"}");

        assertEquals(List.of("ST005", "ST006"), ids(payload));
    }

    @Test
    void privateStudentFieldsAreNeverReturned() {
        String json = jsonMapper.writeValueAsString(execute(new Caller("C03", Role.COACH), "{}"));

        assertFalse(json.contains("phone"));
        assertFalse(json.contains("parent_ids"));
        assertFalse(json.contains("joined_on"));
        assertTrue(json.contains("\"student_id\":\"ST004\""));
    }

    @Test
    void anUnknownOrMismatchedCallerIsForbidden() {
        assertEquals(ErrorCode.FORBIDDEN,
                errorFor(() -> execute(new Caller("P999", Role.PARENT), "{}")).code());
        assertEquals(ErrorCode.FORBIDDEN,
                errorFor(() -> execute(new Caller("ST001", Role.PARENT), "{}")).code());
        assertEquals(ErrorCode.FORBIDDEN,
                errorFor(() -> execute(new Caller("P001", Role.COACH), "{}")).code());
    }

    @Test
    void unknownArgumentsAndWrongTypesAreInvalidRequests() {
        Caller parent = new Caller("P001", Role.PARENT);

        assertEquals(ErrorCode.INVALID_REQUEST,
                errorFor(() -> execute(parent, "{\"student_id\":\"ST001\"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST,
                errorFor(() -> execute(parent, "{\"name\":42}")).code());
    }

    private StudentsPayload execute(Caller caller, String argsJson) {
        return (StudentsPayload) tool.execute(caller, TestData.args(argsJson));
    }

    private static List<String> ids(StudentsPayload payload) {
        return payload.students().stream().map(StudentView::studentId).toList();
    }

    private static ToolException errorFor(Executable action) {
        return assertThrows(ToolException.class, action);
    }
}
