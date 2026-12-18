package com.alcovia.tools.dto;

import com.alcovia.tools.dto.response.StudentsPayload;
import com.alcovia.tools.dto.view.SessionView;
import com.alcovia.tools.dto.view.StudentView;
import com.alcovia.tools.error.ErrorCode;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.Role;
import com.alcovia.tools.model.Session;
import com.alcovia.tools.support.TestData;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ToolResponseJsonTest {

    private final JsonMapper jsonMapper = TestData.jsonMapper();

    @Test
    void successEnvelopeMatchesTheSampleShape() {
        StudentsPayload payload = new StudentsPayload(List.of(
                new StudentView("ST001", "Ishaan Verma", 8, "C01", "active")));

        String json = jsonMapper.writeValueAsString(ToolResponse.success(payload));

        assertEquals(
                "{\"ok\":true,\"data\":{\"students\":[{\"student_id\":\"ST001\",\"name\":\"Ishaan Verma\","
                        + "\"grade\":8,\"coach_id\":\"C01\",\"status\":\"active\"}]}}",
                json);
    }

    @Test
    void failureEnvelopeUsesOneOfTheFourAssignmentCodes() {
        String json = jsonMapper.writeValueAsString(
                ToolResponse.failure(ErrorCode.FORBIDDEN, "Caller P002 may not access student ST001"));

        assertEquals(
                "{\"ok\":false,\"error\":{\"code\":\"forbidden\",\"message\":"
                        + "\"Caller P002 may not access student ST001\"}}",
                json);
    }

    @Test
    void scalarDataKeepsItsOwnJsonTypeInTheSerializedEnvelope() {
        assertEquals("{\"ok\":true,\"data\":\"ST001\"}",
                jsonMapper.writeValueAsString(ToolResponse.success("ST001")));
        assertEquals("{\"ok\":true,\"data\":42}",
                jsonMapper.writeValueAsString(ToolResponse.success(42)));
        assertEquals("{\"ok\":true,\"data\":12.5}",
                jsonMapper.writeValueAsString(ToolResponse.success(12.5)));
        assertEquals("{\"ok\":true,\"data\":true}",
                jsonMapper.writeValueAsString(ToolResponse.success(true)));
        assertEquals("{\"ok\":true,\"data\":false}",
                jsonMapper.writeValueAsString(ToolResponse.success(false)));

        assertTrue(dataNode(ToolResponse.success(42)).isNumber());
        assertTrue(dataNode(ToolResponse.success(12.5)).isNumber());
        assertTrue(dataNode(ToolResponse.success(true)).isBoolean());
        assertTrue(dataNode(ToolResponse.success("ST001")).isString());
    }

    @Test
    void textThatLooksLikeAnotherJsonTypeStaysText() {
        // A payload is data, not JSON to reinterpret: "123" must stay a string inside the
        // envelope, and a document-shaped string must stay a string, not become an object.
        String numberText = jsonMapper.writeValueAsString(ToolResponse.success("123"));
        String booleanText = jsonMapper.writeValueAsString(ToolResponse.success("true"));
        String documentText = jsonMapper.writeValueAsString(ToolResponse.success("{\"ok\":false}"));

        assertEquals("{\"ok\":true,\"data\":\"123\"}", numberText);
        assertEquals("{\"ok\":true,\"data\":\"true\"}", booleanText);
        assertEquals("{\"ok\":true,\"data\":\"{\\\"ok\\\":false}\"}", documentText);
        assertTrue(jsonMapper.readTree(numberText).get("data").isString());
        assertTrue(jsonMapper.readTree(booleanText).get("data").isString());
        assertTrue(jsonMapper.readTree(documentText).get("data").isString());
    }

    @Test
    void objectArrayAndNullDataSerializeInTheirOwnShape() {
        assertEquals("{\"ok\":true,\"data\":[\"ST001\",\"ST002\"]}",
                jsonMapper.writeValueAsString(ToolResponse.success(List.of("ST001", "ST002"))));
        assertEquals("{\"ok\":true,\"data\":{\"students\":[]}}",
                jsonMapper.writeValueAsString(ToolResponse.success(new StudentsPayload(List.of()))));

        // Only one of data and error is ever present, so null data is omitted rather than
        // rendered as a misleading value.
        assertEquals("{\"ok\":true}", jsonMapper.writeValueAsString(ToolResponse.success(null)));
        assertEquals("{\"ok\":false,\"error\":{\"code\":\"forbidden\",\"message\":\"no\"}}",
                jsonMapper.writeValueAsString(ToolResponse.failure(ErrorCode.FORBIDDEN, "no")));
    }

    @Test
    void readsTheCallerFromTheRequestEnvelope() {
        ToolRequest request = jsonMapper.readValue(
                "{\"caller_id\":\"P001\",\"role\":\"parent\",\"args\":{}}", ToolRequest.class);

        assertEquals(Optional.of(new Caller("P001", Role.PARENT)), request.resolveCaller());
    }

    @Test
    void anUnknownRoleDoesNotResolveToACaller() {
        ToolRequest request = jsonMapper.readValue(
                "{\"caller_id\":\"X1\",\"role\":\"admin\",\"args\":{}}", ToolRequest.class);

        assertTrue(request.resolveCaller().isEmpty());
    }

    @Test
    void sessionViewExposesTheFamilySummaryAndNeverTheInternalNote() {
        Session session = new Session("S900", "ST001", "M01", "Karan Oberoi", "mentor_1on1",
                "2026-12-22T18:00:00+05:30", 45, "completed",
                "came prepared with questions", "");

        String json = jsonMapper.writeValueAsString(SessionView.from(session));

        assertEquals(
                "{\"session_id\":\"S900\",\"student_id\":\"ST001\",\"type\":\"mentor_1on1\","
                        + "\"mentor_name\":\"Karan Oberoi\",\"start\":\"2026-12-22T18:00:00+05:30\","
                        + "\"duration_min\":45,\"status\":\"completed\",\"summary\":null}",
                json);
        assertFalse(json.contains("came prepared"));
    }

    private JsonNode dataNode(ToolResponse<?> response) {
        return jsonMapper.readTree(jsonMapper.writeValueAsString(response)).get("data");
    }
}
