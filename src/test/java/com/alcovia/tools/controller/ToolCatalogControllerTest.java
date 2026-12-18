package com.alcovia.tools.controller;

import com.alcovia.tools.service.ActionsLog;
import com.alcovia.tools.service.StateResetService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code GET /tools} and its agreement with the tools that actually run.
 *
 * <p>The definitions are checked twice over: once as the text a model reads (names, descriptions,
 * JSON Schema shape) and once behaviourally, by sending real requests to
 * {@code POST /tools/<tool_name>} and asserting that the arguments the schema advertises are the
 * arguments the implementation accepts or refuses.</p>
 */
@SpringBootTest(properties = "alcovia.actions-log=target/test-actions/actions_log.jsonl")
@AutoConfigureMockMvc
class ToolCatalogControllerTest {

    /** The eight tools named by ASSIGNMENT.md. */
    private static final Set<String> EXPECTED_TOOLS = Set.of(
            "list_students", "get_roadmap", "list_sessions", "get_progress",
            "search_faqs", "reschedule_session", "escalate_to_coach", "log_feedback");

    /** The required arguments ASSIGNMENT.md documents for each tool. */
    private static final Map<String, List<String>> EXPECTED_REQUIRED = Map.of(
            "list_students", List.of(),
            "get_roadmap", List.of("student_id"),
            "list_sessions", List.of("student_id"),
            "get_progress", List.of("student_id"),
            "search_faqs", List.of("query"),
            "reschedule_session", List.of("session_id", "new_datetime"),
            "escalate_to_coach", List.of("student_id", "reason", "summary"),
            "log_feedback", List.of("student_id", "text"));

    /** The optional arguments ASSIGNMENT.md documents for each tool. */
    private static final Map<String, List<String>> EXPECTED_OPTIONAL = Map.of(
            "list_students", List.of("name"),
            "get_roadmap", List.of(),
            "list_sessions", List.of("status"),
            "get_progress", List.of("from", "to"),
            "search_faqs", List.of(),
            "reschedule_session", List.of(),
            "escalate_to_coach", List.of(),
            "log_feedback", List.of());

    /** Valid values for optional arguments that the sample call leaves out. */
    private static final Map<String, Map<String, String>> OPTIONAL_SAMPLE_VALUES = Map.of(
            "list_students", Map.of("name", "Ishaan"));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private StateResetService resetService;

    @Autowired
    private ActionsLog actionsLog;

    private Map<String, JsonNode> sampleRequests;

    @BeforeEach
    void setUp() throws Exception {
        resetService.reset();
        sampleRequests = loadSampleRequests();
    }

    @Test
    void getToolsAnswers200WithTheStandardEnvelopeAndEightTools() throws Exception {
        JsonNode body = listTools();

        assertTrue(body.get("ok").asBoolean());
        JsonNode tools = body.get("data").get("tools");
        assertTrue(tools.isArray(), "data.tools must be an array");
        assertEquals(8, tools.size());
    }

    @Test
    void everyExpectedToolNameAppearsExactlyOnce() throws Exception {
        List<String> names = toolNames(listTools());

        assertEquals(EXPECTED_TOOLS, new HashSet<>(names));
        assertEquals(names.size(), new HashSet<>(names).size(), "a tool name is listed twice");
    }

    @Test
    void everyToolHasItsOwnNonBlankDescriptionForAModelReader() throws Exception {
        Set<String> descriptions = new HashSet<>();

        for (JsonNode tool : tools(listTools())) {
            String name = tool.get("name").asString();
            JsonNode description = tool.get("description");

            assertTrue(description != null && !description.isNull(), name + " has no description");
            String text = description.asString();
            assertFalse(text.isBlank(), name + " has a blank description");
            assertTrue(text.length() >= 80, name + " description is too thin for a model to choose by");
            descriptions.add(text);
        }
        assertEquals(EXPECTED_TOOLS.size(), descriptions.size(),
                "each tool should describe itself, not copy another tool's text");
    }

    @Test
    void everyDescriptionTellsTheReaderWhetherTheToolChangesState() throws Exception {
        for (JsonNode tool : tools(listTools())) {
            String name = tool.get("name").asString();
            String description = tool.get("description").asString();

            assertTrue(description.contains("Read-only") || description.contains("Changes runtime state"),
                    name + " description should say whether it changes state");
        }
    }

    @Test
    void everyToolHasAValidJsonArgumentSchema() throws Exception {
        for (JsonNode tool : tools(listTools())) {
            String name = tool.get("name").asString();
            JsonNode schema = tool.get("schema");

            assertTrue(schema != null && schema.isObject(), name + " has no schema object");
            assertEquals("object", schema.get("type").asString(), name + " schema type");
            assertTrue(schema.get("properties").isObject(), name + " schema properties");
            assertTrue(schema.get("required").isArray(), name + " schema required");
            assertTrue(schema.has("additionalProperties"),
                    name + " schema must state whether unknown properties are allowed");
            assertFalse(schema.get("additionalProperties").asBoolean(),
                    name + " rejects unknown arguments, so additionalProperties must be false");
            assertFalse(schema.has("additional_properties"),
                    name + " schema leaked the snake_case mapper as additional_properties");

            Map<String, JsonNode> properties = properties(schema);
            for (Map.Entry<String, JsonNode> property : properties.entrySet()) {
                String argument = property.getKey();
                JsonNode definition = property.getValue();

                assertTrue(definition.isObject(), name + "." + argument + " definition");
                assertEquals("string", definition.get("type").asString(),
                        name + "." + argument + " is a string in the implementation");
                assertFalse(definition.get("description").asString().isBlank(),
                        name + "." + argument + " has no description");
                if (definition.has("enum")) {
                    assertTrue(definition.get("enum").isArray() && definition.get("enum").size() > 0,
                            name + "." + argument + " enum must be a non-empty array");
                }
            }

            for (JsonNode requiredName : schema.get("required")) {
                assertTrue(properties.containsKey(requiredName.asString()),
                        name + " requires '" + requiredName.asString() + "' but never declares it");
            }
        }
    }

    @Test
    void theSchemasListExactlyTheArgumentsAssignmentMdDocumentsForEachTool() throws Exception {
        for (JsonNode tool : tools(listTools())) {
            String name = tool.get("name").asString();
            JsonNode schema = tool.get("schema");

            Set<String> required = new HashSet<>();
            for (JsonNode requiredName : schema.get("required")) {
                required.add(requiredName.asString());
            }
            assertEquals(new HashSet<>(EXPECTED_REQUIRED.get(name)), required,
                    name + " required arguments");

            Set<String> declared = new HashSet<>(properties(schema).keySet());
            Set<String> expected = new HashSet<>(EXPECTED_REQUIRED.get(name));
            expected.addAll(EXPECTED_OPTIONAL.get(name));
            assertEquals(expected, declared, name + " declared arguments");
        }
    }

    @Test
    void onlyTheArgumentTheImplementationRestrictsAdvertisesAnEnum() throws Exception {
        for (JsonNode tool : tools(listTools())) {
            String name = tool.get("name").asString();
            for (Map.Entry<String, JsonNode> property : properties(tool.get("schema")).entrySet()) {
                boolean restricted = name.equals("list_sessions") && property.getKey().equals("status");

                assertEquals(restricted, property.getValue().has("enum"),
                        name + "." + property.getKey() + " must advertise an enum only if the code enforces one");
            }
        }
    }

    @Test
    void theDateArgumentsAdvertiseTheFormatTheImplementationParses() throws Exception {
        JsonNode catalog = listTools();

        assertEquals("date", property(catalog, "get_progress", "from").get("format").asString());
        assertEquals("date", property(catalog, "get_progress", "to").get("format").asString());
        assertEquals("date-time",
                property(catalog, "reschedule_session", "new_datetime").get("format").asString());
    }

    @Test
    void requiredArgumentsMatchTheImplementation() throws Exception {
        for (JsonNode tool : tools(listTools())) {
            String name = tool.get("name").asString();
            for (JsonNode requiredName : tool.get("schema").get("required")) {
                String argument = requiredName.asString();
                JsonNode request = withArgs(sampleRequests.get(name), args -> args.remove(argument));

                CallResult result = call(name, request);

                assertEquals(400, result.status(), name + " without required '" + argument + "'");
                assertEquals("invalid_request", result.body().get("error").get("code").asString());
                assertTrue(result.body().get("error").get("message").asString()
                                .contains("Missing required argument '" + argument + "'"),
                        name + " should name the missing argument '" + argument + "': " + result.body());
            }
        }
    }

    @Test
    void optionalArgumentsCanBeLeftOutAndAreAcceptedWhenSupplied() throws Exception {
        for (JsonNode tool : tools(listTools())) {
            String name = tool.get("name").asString();
            Set<String> required = new HashSet<>();
            for (JsonNode requiredName : tool.get("schema").get("required")) {
                required.add(requiredName.asString());
            }

            JsonNode withoutOptional = withArgs(sampleRequests.get(name), args -> {
                for (String field : fieldNames(args)) {
                    if (!required.contains(field)) {
                        args.remove(field);
                    }
                }
            });
            CallResult minimal = call(name, withoutOptional);
            assertEquals(200, minimal.status(),
                    name + " should run with only its required arguments: " + minimal.body());

            JsonNode withEveryArgument = withArgs(sampleRequests.get(name), args ->
                    OPTIONAL_SAMPLE_VALUES.getOrDefault(name, Map.of()).forEach(args::put));
            CallResult full = call(name, withEveryArgument);
            assertEquals(200, full.status(),
                    name + " should accept every optional argument its schema advertises: " + full.body());
        }
    }

    @Test
    void unknownArgumentsAreRejectedTheSameWayForEveryTool() throws Exception {
        for (JsonNode tool : tools(listTools())) {
            String name = tool.get("name").asString();
            JsonNode request = withArgs(sampleRequests.get(name),
                    args -> args.put("unexpected_argument", "x"));

            CallResult result = call(name, request);

            assertEquals(400, result.status(), name + " with an unknown argument");
            assertEquals("invalid_request", result.body().get("error").get("code").asString());
            assertTrue(result.body().get("error").get("message").asString()
                            .contains("Unknown argument 'unexpected_argument'"),
                    name + " should name the unknown argument: " + result.body());
            assertFalse(result.body().has("data"), name + " must not return data on a refusal");
        }
    }

    @Test
    void everyAdvertisedEnumValueIsAcceptedByTheImplementation() throws Exception {
        JsonNode template = sampleRequests.get("list_sessions");
        for (JsonNode allowed : property(listTools(), "list_sessions", "status").get("enum")) {
            String value = allowed.asString();
            JsonNode request = withArgs(template, args -> args.put("status", value));

            CallResult result = call("list_sessions", request);

            assertEquals(200, result.status(),
                    "status '" + value + "' is advertised but refused: " + result.body());
        }
    }

    @Test
    void listingToolsChangesNothingAndRepeatsIdentically() throws Exception {
        String first = jsonMapper.writeValueAsString(listTools());
        String second = jsonMapper.writeValueAsString(listTools());

        assertEquals(first, second);
        assertEquals(200, call("list_students", sampleRequests.get("list_students")).status());
        assertTrue(actionsLog.entries().isEmpty());
    }

    @Test
    void postToolsAndResetStillWorkAfterListingTools() throws Exception {
        listTools();

        CallResult feedback = call("log_feedback", sampleRequests.get("log_feedback"));
        assertEquals(200, feedback.status());
        assertTrue(feedback.body().get("ok").asBoolean());

        MvcResult reset = mockMvc.perform(post("/reset")).andExpect(status().isOk()).andReturn();
        JsonNode resetBody = jsonMapper.readTree(reset.getResponse().getContentAsString());
        assertTrue(resetBody.get("ok").asBoolean());
        assertTrue(resetBody.get("data").get("reset").asBoolean());
        assertTrue(actionsLog.entries().isEmpty());

        CallResult sessions = call("list_sessions", sampleRequests.get("list_sessions"));
        assertEquals(200, sessions.status());
        assertTrue(sessions.body().get("ok").asBoolean());
    }

    @Test
    void theStatusFilterSchemaAndTheParserSayTheSameThingAboutCase() throws Exception {
        JsonNode status = property(listTools(), "list_sessions", "status");

        List<String> advertised = new ArrayList<>();
        for (JsonNode value : status.get("enum")) {
            advertised.add(value.asString());
        }
        assertEquals(List.of("upcoming", "past"), advertised);
        assertTrue(status.get("description").asString().toLowerCase(Locale.ROOT).contains("case-insensitive"),
                "the schema must warn that the filter is matched case-insensitively, as the parser does");

        JsonNode request = withArgs(sampleRequests.get("list_sessions"), args -> args.put("status", "UPCOMING"));
        CallResult result = call("list_sessions", request);
        assertEquals(200, result.status());
        assertTrue(result.body().get("ok").asBoolean());
    }

    private JsonNode listTools() throws Exception {
        MvcResult result = mockMvc.perform(get("/tools"))
                .andExpect(status().isOk())
                .andReturn();
        return jsonMapper.readTree(result.getResponse().getContentAsString());
    }

    private List<JsonNode> tools(JsonNode body) {
        List<JsonNode> tools = new ArrayList<>();
        for (JsonNode tool : body.get("data").get("tools")) {
            tools.add(tool);
        }
        return tools;
    }

    private List<String> toolNames(JsonNode body) {
        List<String> names = new ArrayList<>();
        for (JsonNode tool : tools(body)) {
            names.add(tool.get("name").asString());
        }
        return names;
    }

    private Map<String, JsonNode> properties(JsonNode schema) {
        return jsonMapper.convertValue(schema.get("properties"),
                new TypeReference<Map<String, JsonNode>>() {
                });
    }

    private JsonNode property(JsonNode body, String toolName, String argumentName) {
        for (JsonNode tool : tools(body)) {
            if (tool.get("name").asString().equals(toolName)) {
                return properties(tool.get("schema")).get(argumentName);
            }
        }
        throw new AssertionError("No tool named " + toolName);
    }

    private List<String> fieldNames(JsonNode args) {
        Map<String, Object> values = jsonMapper.convertValue(args, new TypeReference<Map<String, Object>>() {
        });
        return new ArrayList<>(values.keySet());
    }

    private JsonNode withArgs(JsonNode request, Consumer<ObjectNode> mutation) {
        ObjectNode copy = (ObjectNode) request.deepCopy();
        ObjectNode args = (ObjectNode) copy.get("args");
        mutation.accept(args);
        return copy;
    }

    private CallResult call(String tool, JsonNode request) throws Exception {
        MvcResult result = mockMvc.perform(post("/tools/" + tool)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(request)))
                .andReturn();
        return new CallResult(result.getResponse().getStatus(),
                jsonMapper.readTree(result.getResponse().getContentAsString()));
    }

    private Map<String, JsonNode> loadSampleRequests() throws Exception {
        JsonNode samples = jsonMapper.readTree(Files.readString(Path.of("data/sample_calls.json")));
        Map<String, JsonNode> requests = new HashMap<>();
        for (JsonNode sample : samples) {
            requests.put(sample.get("tool").asString(), sample.get("request"));
        }
        return requests;
    }

    private record CallResult(int status, JsonNode body) {
    }
}
