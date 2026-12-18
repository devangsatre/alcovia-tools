package com.alcovia.tools.controller;

import com.alcovia.tools.model.Session;
import com.alcovia.tools.service.DataStore;
import com.alcovia.tools.state.RuntimeStateManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "alcovia.actions-log=target/test-actions/actions_log.jsonl")
@AutoConfigureMockMvc
class ToolControllerTest {

    private static final Set<String> READ_ONLY_TOOLS = Set.of(
            "list_students", "get_roadmap", "list_sessions", "get_progress", "search_faqs");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private RuntimeStateManager runtimeStates;

    @Autowired
    private DataStore dataStore;

    @BeforeEach
    void resetState() {
        runtimeStates.reset();
    }

    @Test
    void everyReadOnlySampleCallProducesTheDocumentedResponse() throws Exception {
        JsonNode samples = jsonMapper.readTree(Files.readString(Path.of("data/sample_calls.json")));
        int compared = 0;
        for (JsonNode sample : samples) {
            String tool = sample.get("tool").asString();
            if (!READ_ONLY_TOOLS.contains(tool)) {
                continue;
            }
            String request = jsonMapper.writeValueAsString(sample.get("request"));
            JsonNode actual = call(tool, request, 200);
            assertEquals(sample.get("response"), actual, "response of " + tool);
            compared++;
        }
        assertEquals(READ_ONLY_TOOLS.size(), compared);
    }

    @Test
    void aForbiddenCallReturns403WithTheStandardErrorEnvelope() throws Exception {
        JsonNode response = call("get_roadmap",
                "{\"caller_id\":\"P001\",\"role\":\"parent\",\"args\":{\"student_id\":\"ST002\"}}", 403);

        assertFalse(response.get("ok").asBoolean());
        assertEquals("forbidden", response.get("error").get("code").asString());
        assertFalse(response.get("error").get("message").asString().isBlank());
        assertFalse(response.has("data"));
    }

    @Test
    void aRefusedRescheduleOverHttpNeverNamesTheSessionOwner() throws Exception {
        // S005 belongs to ST014. The refused caller only supplied a session id, so the error
        // text must not hand over the student that session belongs to.
        MvcResult result = mockMvc.perform(post("/tools/reschedule_session")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"caller_id\":\"P001\",\"role\":\"parent\",\"args\":"
                                + "{\"session_id\":\"S005\","
                                + "\"new_datetime\":\"2026-12-28T17:30:00+05:30\"}}"))
                .andExpect(status().isForbidden())
                .andReturn();
        String rawJson = result.getResponse().getContentAsString();
        JsonNode response = jsonMapper.readTree(rawJson);

        assertFalse(response.get("ok").asBoolean());
        assertEquals("forbidden", response.get("error").get("code").asString());
        assertTrue(response.get("error").get("message").asString().contains("S005"));
        assertFalse(response.has("data"));
        assertFalse(rawJson.contains("ST014"),
                "the refusal told an unrelated caller whose session S005 is: " + rawJson);

        // The session itself did not move.
        JsonNode listed = call("list_sessions",
                "{\"caller_id\":\"P014\",\"role\":\"parent\",\"args\":{\"student_id\":\"ST014\"}}",
                200);
        JsonNode s005 = null;
        for (JsonNode session : listed.get("data").get("sessions")) {
            if ("S005".equals(session.get("session_id").asString())) {
                s005 = session;
            }
        }
        assertEquals("2026-12-29T16:30:00+05:30", s005.get("start").asString());
    }

    @Test
    void anAuthorisedRescheduleOverHttpStillReturnsTheMovedSession() throws Exception {
        JsonNode response = call("reschedule_session",
                "{\"caller_id\":\"P014\",\"role\":\"parent\",\"args\":{\"session_id\":\"S005\","
                        + "\"new_datetime\":\"2026-12-28T17:30:00+05:30\"}}",
                200);

        assertTrue(response.get("ok").asBoolean());
        JsonNode session = response.get("data").get("session");
        assertEquals("S005", session.get("session_id").asString());
        assertEquals("ST014", session.get("student_id").asString());
        assertEquals("2026-12-28T17:30:00+05:30", session.get("start").asString());
    }

    @Test
    void anUnknownStudentReturns404NotFound() throws Exception {
        JsonNode response = call("list_sessions",
                "{\"caller_id\":\"ST001\",\"role\":\"teen\",\"args\":{\"student_id\":\"ST999\"}}", 404);

        assertEquals("not_found", response.get("error").get("code").asString());
    }

    @Test
    void anInvalidArgumentReturns400InvalidRequest() throws Exception {
        JsonNode response = call("list_sessions",
                "{\"caller_id\":\"ST001\",\"role\":\"teen\",\"args\":{\"student_id\":\"ST001\",\"status\":\"soon\"}}",
                400);

        assertEquals("invalid_request", response.get("error").get("code").asString());
    }

    @Test
    void anUnsearchableQueryReturns400NeedsClarification() throws Exception {
        JsonNode response = call("search_faqs",
                "{\"caller_id\":\"ST001\",\"role\":\"teen\",\"args\":{\"query\":\"what is\"}}", 400);

        assertEquals("needs_clarification", response.get("error").get("code").asString());
    }

    @Test
    void anUnknownToolReturns404NotFound() throws Exception {
        JsonNode response = call("no_such_tool",
                "{\"caller_id\":\"ST001\",\"role\":\"teen\",\"args\":{}}", 404);

        assertEquals("not_found", response.get("error").get("code").asString());
    }

    @Test
    void aMalformedBodyIsAnInvalidRequestNotAFrameworkError() throws Exception {
        JsonNode notJson = call("search_faqs", "{not json", 400);
        JsonNode notAnObject = call("search_faqs", "[\"refund\"]", 400);
        JsonNode missingBody = callWithEmptyBody("search_faqs", 400);

        assertEquals("invalid_request", notJson.get("error").get("code").asString());
        assertEquals("invalid_request", notAnObject.get("error").get("code").asString());
        assertEquals("invalid_request", missingBody.get("error").get("code").asString());
    }

    @Test
    void aMissingCallerIdOrUnknownRoleIsForbidden() throws Exception {
        JsonNode noCaller = call("list_students", "{\"role\":\"parent\",\"args\":{}}", 403);
        JsonNode unknownRole = call("list_students",
                "{\"caller_id\":\"P001\",\"role\":\"admin\",\"args\":{}}", 403);

        assertEquals("forbidden", noCaller.get("error").get("code").asString());
        assertEquals("forbidden", unknownRole.get("error").get("code").asString());
    }

    @Test
    void aCancelledSessionIsStillListedInItsTimeWindowWithItsStatus() throws Exception {
        JsonNode response = call("list_sessions",
                "{\"caller_id\":\"ST004\",\"role\":\"teen\",\"args\":{\"student_id\":\"ST004\",\"status\":\"upcoming\"}}",
                200);
        JsonNode sessions = response.get("data").get("sessions");

        assertEquals(2, sessions.size());
        assertEquals("S009", sessions.get(0).get("session_id").asString());
        assertEquals("cancelled", sessions.get(0).get("status").asString());
        assertTrue(sessions.get(0).get("summary").isNull());
    }

    @Test
    void theRuntimeStateIsVisibleOverHttpUntilItIsReset() throws Exception {
        String upcomingRequest =
                "{\"caller_id\":\"ST001\",\"role\":\"teen\",\"args\":{\"student_id\":\"ST001\",\"status\":\"upcoming\"}}";
        String originalJson = callResult("list_sessions", upcomingRequest, 200)
                .getResponse().getContentAsString();
        assertTrue(originalJson.contains("S001"));
        assertTrue(originalJson.contains("2026-12-22T18:00:00+05:30"));

        // Move S001 into the past, as a reschedule tool would.
        Session s001 = dataStore.findSession("S001").orElseThrow();
        runtimeStates.current().overrideSession(new Session(
                s001.sessionId(), s001.studentId(), s001.mentorId(), s001.mentorName(), s001.type(),
                "2026-12-01T10:00:00+05:30", s001.durationMin(), s001.status(),
                s001.internalNote(), s001.summaryForFamily()));

        String movedJson = callResult("list_sessions", upcomingRequest, 200)
                .getResponse().getContentAsString();
        assertFalse(movedJson.contains("S001"));
        assertTrue(movedJson.contains("S016"));

        mockMvc.perform(post("/internal/state/reset")).andExpect(status().isOk());

        String resetJson = callResult("list_sessions", upcomingRequest, 200)
                .getResponse().getContentAsString();
        assertTrue(resetJson.contains("2026-12-22T18:00:00+05:30"));
    }

    private JsonNode call(String tool, String body, int expectedStatus) throws Exception {
        MvcResult result = callResult(tool, body, expectedStatus);
        return jsonMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode callWithEmptyBody(String tool, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(post("/tools/" + tool)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().is(expectedStatus))
                .andReturn();
        return jsonMapper.readTree(result.getResponse().getContentAsString());
    }

    private MvcResult callResult(String tool, String body, int expectedStatus) throws Exception {
        return mockMvc.perform(post("/tools/" + tool)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().is(expectedStatus))
                .andReturn();
    }
}
