package com.alcovia.tools.tool;

import com.alcovia.tools.dto.ToolRequest;
import com.alcovia.tools.dto.ToolResponse;
import com.alcovia.tools.error.ToolException;
import com.alcovia.tools.model.Caller;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Objects;

/**
 * The single path from an HTTP tool call to a {@link Tool}.
 *
 * <p>The dispatcher owns the parts of a call that are the same for every tool: resolving the
 * named tool, parsing the request envelope, turning {@code caller_id}/{@code role} into a
 * {@link Caller}, binding the {@code args} tree through {@link ToolArgs}, and wrapping the
 * payload in the one success envelope. A malformed body, an unknown tool and an unidentified
 * caller all fail with the standard {@link ToolException} codes, so the error contract is the
 * same no matter how early the call failed.</p>
 */
@Service
public class ToolDispatcher {

    private final ToolRegistry registry;
    private final JsonMapper jsonMapper;

    public ToolDispatcher(ToolRegistry registry, JsonMapper jsonMapper) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.jsonMapper = Objects.requireNonNull(jsonMapper, "jsonMapper");
    }

    /**
     * Runs one tool call.
     *
     * @param toolName    the tool named in the request path
     * @param requestBody the raw JSON body ({@code caller_id}, {@code role}, {@code args})
     * @throws ToolException for every tool-level failure
     */
    public ToolResponse<Object> invoke(String toolName, String requestBody) {
        Tool tool = registry.find(toolName)
                .orElseThrow(() -> ToolException.notFound("No tool named " + toolName));

        ToolRequest request = parseRequest(requestBody);
        Caller caller = request.resolveCaller()
                .orElseThrow(() -> ToolException.forbidden("The caller is not identified"));
        ToolArgs args = ToolArgs.read(jsonMapper, request.args());

        return ToolResponse.success(tool.execute(caller, args));
    }

    private ToolRequest parseRequest(String requestBody) {
        if (requestBody == null || requestBody.isBlank()) {
            throw ToolException.invalidRequest("A JSON request body is required");
        }
        JsonNode tree;
        try {
            tree = jsonMapper.readTree(requestBody);
        } catch (RuntimeException ex) {
            throw ToolException.invalidRequest("Request body is not valid JSON");
        }
        if (tree == null || !tree.isObject()) {
            throw ToolException.invalidRequest("Request body must be a JSON object");
        }
        requireOptionalStringField(tree, "caller_id");
        requireOptionalStringField(tree, "role");
        try {
            return jsonMapper.treeToValue(tree, ToolRequest.class);
        } catch (RuntimeException ex) {
            throw ToolException.invalidRequest(
                    "Request body must have string 'caller_id' and 'role' fields and an 'args' object");
        }
    }

    /**
     * Refuses an envelope field that is present but is not a JSON string.
     *
     * <p>Jackson would otherwise coerce a number or a boolean into text, so {@code "caller_id": 123}
     * would look like the caller id "123" instead of a malformed request. A missing or JSON
     * {@code null} field is left alone: that is an unidentified caller, not a wrong type.</p>
     */
    private static void requireOptionalStringField(JsonNode tree, String fieldName) {
        JsonNode value = tree.get(fieldName);
        if (value != null && !value.isNull() && !value.isString()) {
            throw ToolException.invalidRequest("Field '" + fieldName + "' must be a string");
        }
    }
}
