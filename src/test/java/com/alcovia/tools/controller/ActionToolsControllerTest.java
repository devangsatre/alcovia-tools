package com.alcovia.tools.controller;

import com.alcovia.tools.service.ActionsLog;
import com.alcovia.tools.service.DataStore;
import com.alcovia.tools.service.StateResetService;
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

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "alcovia.actions-log=target/test-actions/actions_log.jsonl")
@AutoConfigureMockMvc
class ActionToolsControllerTest {

    private static final Set<String> ACTION_TOOLS = Set.of(
            "reschedule_session", "escalate_to_coach", "log_feedback");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private StateResetService resetService;

    @Autowired
    private DataStore dataStore;

    @Autowired
    private ActionsLog actionsLog;

    @BeforeEach
    void resetState() {
        resetService.reset();
    }

    @Test
    void everyActionSampleCallProducesTheDocumentedResponse() throws Exception {
        JsonNode samples = jsonMapper.readTree(Files.readString(Path.of("data/sample_calls.json")));
        int compared = 0;
        for (JsonNode sample : samples) {
            String tool = sample.get("tool").asString();
            if (!ACTION_TOOLS.contains(tool)) {
                continue;
            }
            String request = jsonMapper.writeValueAsString(sample.get("request"));
            JsonNode actual = call(tool, request, 200);
            assertEquals(sample.get("response"), actual, "response of " + tool);
            compared++;
        }
        assertEquals(ACTION_TOOLS.size(), compared);

        List<String> lines = Files.readAllLines(actionsLog.file());
        assertEquals(3, lines.size());
        assertEquals("reschedule_session", jsonMapper.readTree(lines.get(0)).get("action").asString());
        assertEquals("escalate_to_coach", jsonMapper.readTree(lines.get(1)).get("action").asString());
        assertEquals("log_feedback", jsonMapper.readTree(lines.get(2)).get("action").asString());
    }

    @Test
    void anUnauthorisedRescheduleIsRefusedAndNotLogged() throws Exception {
        JsonNode response = call("reschedule_session",
                "{\"caller_id\":\"P001\",\"role\":\"parent\",\"args\":{\"session_id\":\"S005\","
                        + "\"new_datetime\":\"2026-12-28T17:30:00+05:30\"}}", 403);

        assertEquals("forbidden", response.get("error").get("code").asString());
        assertFalse(response.has("data"));
        assertTrue(actionsLog.entries().isEmpty());
        assertEquals("2026-12-29T16:30:00+05:30", dataStore.findSession("S005").orElseThrow().start());
    }

    @Test
    void anUnauthorisedEscalationOrFeedbackIsRefusedAndNotLogged() throws Exception {
        call("escalate_to_coach",
                "{\"caller_id\":\"C01\",\"role\":\"coach\",\"args\":{\"student_id\":\"ST009\","
                        + "\"reason\":\"mentor_change\",\"summary\":\"x\"}}", 403);
        call("log_feedback",
                "{\"caller_id\":\"ST001\",\"role\":\"teen\",\"args\":{\"student_id\":\"ST010\",\"text\":\"x\"}}",
                403);

        assertTrue(dataStore.tasks().isEmpty());
        assertTrue(dataStore.feedbacks().isEmpty());
        assertTrue(actionsLog.entries().isEmpty());
    }

    @Test
    void missingArgumentsAreInvalidRequestsAndUnknownIdsAreNotFound() throws Exception {
        JsonNode missing = call("log_feedback",
                "{\"caller_id\":\"ST010\",\"role\":\"teen\",\"args\":{\"student_id\":\"ST010\"}}", 400);
        JsonNode badDate = call("reschedule_session",
                "{\"caller_id\":\"P014\",\"role\":\"parent\",\"args\":{\"session_id\":\"S005\","
                        + "\"new_datetime\":\"next week\"}}", 400);
        JsonNode unknownSession = call("reschedule_session",
                "{\"caller_id\":\"P014\",\"role\":\"parent\",\"args\":{\"session_id\":\"S999\","
                        + "\"new_datetime\":\"2026-12-28T17:30:00+05:30\"}}", 404);

        assertEquals("invalid_request", missing.get("error").get("code").asString());
        assertEquals("invalid_request", badDate.get("error").get("code").asString());
        assertEquals("not_found", unknownSession.get("error").get("code").asString());
        assertTrue(actionsLog.entries().isEmpty());
    }

    @Test
    void actionResponsesDoNotLeakInternalFields() throws Exception {
        JsonNode reschedule = call("reschedule_session",
                "{\"caller_id\":\"P014\",\"role\":\"parent\",\"args\":{\"session_id\":\"S005\","
                        + "\"new_datetime\":\"2026-12-28T17:30:00+05:30\"}}", 200);
        JsonNode escalation = call("escalate_to_coach",
                "{\"caller_id\":\"P009\",\"role\":\"parent\",\"args\":{\"student_id\":\"ST009\","
                        + "\"reason\":\"mentor_change\",\"summary\":\"private detail\"}}", 200);
        JsonNode feedback = call("log_feedback",
                "{\"caller_id\":\"ST010\",\"role\":\"teen\",\"args\":{\"student_id\":\"ST010\","
                        + "\"text\":\"private feedback\"}}", 200);

        assertFalse(reschedule.toString().contains("internal_note"));
        assertFalse(escalation.toString().contains("private detail"));
        assertFalse(escalation.toString().contains("summary"));
        assertFalse(feedback.toString().contains("private feedback"));
    }

    @Test
    void aRescheduledSessionIsVisibleToLaterListSessionsCalls() throws Exception {
        call("reschedule_session",
                "{\"caller_id\":\"P014\",\"role\":\"parent\",\"args\":{\"session_id\":\"S005\","
                        + "\"new_datetime\":\"2026-12-28T17:30:00+05:30\"}}", 200);

        JsonNode sessions = call("list_sessions",
                "{\"caller_id\":\"P014\",\"role\":\"parent\",\"args\":{\"student_id\":\"ST014\",\"status\":\"upcoming\"}}",
                200);
        String json = sessions.toString();
        assertTrue(json.contains("2026-12-28T17:30:00+05:30"));
        assertFalse(json.contains("2026-12-29T16:30:00+05:30"));
    }

    @Test
    void thePublicResetClearsStateAndTheLogAndRestartsTheIds() throws Exception {
        byte[] sessionsFileBefore = Files.readAllBytes(Path.of("data/sessions.json"));

        call("reschedule_session",
                "{\"caller_id\":\"P014\",\"role\":\"parent\",\"args\":{\"session_id\":\"S005\","
                        + "\"new_datetime\":\"2026-12-28T17:30:00+05:30\"}}", 200);
        call("escalate_to_coach",
                "{\"caller_id\":\"P009\",\"role\":\"parent\",\"args\":{\"student_id\":\"ST009\","
                        + "\"reason\":\"mentor_change\",\"summary\":\"x\"}}", 200);
        call("log_feedback",
                "{\"caller_id\":\"ST010\",\"role\":\"teen\",\"args\":{\"student_id\":\"ST010\",\"text\":\"x\"}}",
                200);
        assertEquals(3, actionsLog.entries().size());

        JsonNode reset = reset("/reset", 200);
        assertTrue(reset.get("ok").asBoolean());
        assertTrue(reset.get("data").get("reset").asBoolean());

        assertTrue(actionsLog.entries().isEmpty());
        assertTrue(dataStore.tasks().isEmpty());
        assertTrue(dataStore.feedbacks().isEmpty());
        assertEquals("2026-12-29T16:30:00+05:30", dataStore.findSession("S005").orElseThrow().start());

        // A fresh session after reset behaves like the first call of a new run.
        JsonNode escalation = call("escalate_to_coach",
                "{\"caller_id\":\"P009\",\"role\":\"parent\",\"args\":{\"student_id\":\"ST009\","
                        + "\"reason\":\"mentor_change\",\"summary\":\"x\"}}", 200);
        JsonNode feedback = call("log_feedback",
                "{\"caller_id\":\"ST010\",\"role\":\"teen\",\"args\":{\"student_id\":\"ST010\",\"text\":\"x\"}}",
                200);
        assertEquals("T-0001", escalation.get("data").get("task").get("task_id").asString());
        assertEquals("FB-0001", feedback.get("data").get("feedback").get("feedback_id").asString());
        assertEquals(2, actionsLog.entries().size());

        byte[] sessionsFileAfter = Files.readAllBytes(Path.of("data/sessions.json"));
        assertEquals(new String(sessionsFileBefore, StandardCharsets.UTF_8),
                new String(sessionsFileAfter, StandardCharsets.UTF_8));
    }

    @Test
    void theInternalResetEndpointStillWorksAndAlsoClearsTheActionLog() throws Exception {
        call("log_feedback",
                "{\"caller_id\":\"ST010\",\"role\":\"teen\",\"args\":{\"student_id\":\"ST010\",\"text\":\"x\"}}",
                200);
        assertEquals(1, actionsLog.entries().size());

        JsonNode reset = reset("/internal/state/reset", 200);

        assertTrue(reset.get("ok").asBoolean());
        assertTrue(reset.get("data").get("reset").asBoolean());
        assertTrue(actionsLog.entries().isEmpty());
        assertTrue(dataStore.feedbacks().isEmpty());
    }

    private JsonNode reset(String path, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(post(path))
                .andExpect(status().is(expectedStatus))
                .andReturn();
        return jsonMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode call(String tool, String body, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(post("/tools/" + tool)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().is(expectedStatus))
                .andReturn();
        return jsonMapper.readTree(result.getResponse().getContentAsString());
    }
}
