package com.alcovia.tools.tool;

import com.alcovia.tools.dto.ToolResponse;
import com.alcovia.tools.error.ErrorCode;
import com.alcovia.tools.error.ToolException;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.support.TestData;
import com.alcovia.tools.tool.schema.ToolSchema;
import com.alcovia.tools.tool.schema.ToolSchemaBuilder;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The request envelope every {@code POST /tools/<tool_name>} call arrives in.
 *
 * <p>The dispatcher, not the individual tools, decides what a malformed or unidentified call
 * looks like, so the same four error codes come back no matter which tool was named.</p>
 */
class ToolDispatcherTest {

    private final JsonMapper jsonMapper = TestData.jsonMapper();

    private final ToolDispatcher dispatcher = new ToolDispatcher(
            new ToolRegistry(List.of(new EchoStudentTool())), jsonMapper);

    @Test
    void aWellFormedCallReturnsTheToolPayloadInTheSuccessEnvelope() {
        ToolResponse<Object> response = dispatcher.invoke("echo_student",
                "{\"caller_id\":\"ST001\",\"role\":\"teen\",\"args\":{\"student_id\":\"ST001\"}}");

        assertTrue(response.ok());
        assertEquals("ST001:ST001", response.data());
        assertNull(response.error());
    }

    @Test
    void anUnknownToolIsNotFoundBeforeTheBodyIsRead() {
        ToolException error = assertThrows(ToolException.class,
                () -> dispatcher.invoke("no_such_tool", "{not json"));

        assertEquals(ErrorCode.NOT_FOUND, error.code());
    }

    @Test
    void aMissingOrUnparseableBodyIsAnInvalidRequest() {
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor("echo_student", " ").code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor("echo_student", "{not json").code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor("echo_student", "[\"echo_student\"]").code());
    }

    @Test
    void aNonStringEnvelopeFieldIsRejectedRatherThanCoerced() {
        // Jackson would otherwise turn 123 into "123" and true into "true".
        ToolException numericCaller = errorFor("echo_student",
                "{\"caller_id\":123,\"role\":\"parent\",\"args\":{}}");
        ToolException booleanRole = errorFor("echo_student",
                "{\"caller_id\":\"P001\",\"role\":true,\"args\":{}}");

        assertEquals(ErrorCode.INVALID_REQUEST, numericCaller.code());
        assertTrue(numericCaller.getMessage().contains("caller_id"));
        assertEquals(ErrorCode.INVALID_REQUEST, booleanRole.code());
        assertTrue(booleanRole.getMessage().contains("role"));
    }

    @Test
    void anObjectOrArrayEnvelopeFieldIsRejectedRatherThanReadAsText() {
        ToolException objectCaller = errorFor("echo_student",
                "{\"caller_id\":{\"id\":\"P001\"},\"role\":\"parent\",\"args\":{}}");
        ToolException arrayRole = errorFor("echo_student",
                "{\"caller_id\":\"P001\",\"role\":[\"parent\"],\"args\":{}}");

        assertEquals(ErrorCode.INVALID_REQUEST, objectCaller.code());
        assertTrue(objectCaller.getMessage().contains("caller_id"));
        assertEquals(ErrorCode.INVALID_REQUEST, arrayRole.code());
        assertTrue(arrayRole.getMessage().contains("role"));
    }

    @Test
    void anArgumentValueThatIsNotAStringIsRejectedRatherThanCoerced() {
        ToolException number = errorFor("echo_student",
                "{\"caller_id\":\"ST001\",\"role\":\"teen\",\"args\":{\"student_id\":123}}");
        ToolException object = errorFor("echo_student",
                "{\"caller_id\":\"ST001\",\"role\":\"teen\",\"args\":{\"student_id\":{\"id\":\"ST001\"}}}");

        assertEquals(ErrorCode.INVALID_REQUEST, number.code());
        assertTrue(number.getMessage().contains("student_id"));
        assertEquals(ErrorCode.INVALID_REQUEST, object.code());
        assertTrue(object.getMessage().contains("student_id"));
    }

    @Test
    void aScalarOrArrayArgsTreeIsRejectedRatherThanTreatedAsEmptyArguments() {
        for (String tree : List.of("5", "12.5", "true", "\"ST001\"", "[\"ST001\"]")) {
            ToolException error = errorFor("echo_student",
                    "{\"caller_id\":\"ST001\",\"role\":\"teen\",\"args\":" + tree + "}");

            assertEquals(ErrorCode.INVALID_REQUEST, error.code(), "args " + tree);
            assertTrue(error.getMessage().contains("args"), "args " + tree);
        }
    }

    @Test
    void aMissingNullOrUnknownCallerIsForbidden() {
        assertEquals(ErrorCode.FORBIDDEN, errorFor("echo_student",
                "{\"role\":\"parent\",\"args\":{}}").code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor("echo_student",
                "{\"caller_id\":null,\"role\":\"parent\",\"args\":{}}").code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor("echo_student",
                "{\"caller_id\":\"P001\",\"role\":\"admin\",\"args\":{}}").code());
    }

    @Test
    void nonObjectArgsAreAnInvalidRequestAndMissingArgsAreEmpty() {
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor("echo_student",
                "{\"caller_id\":\"ST001\",\"role\":\"teen\",\"args\":[\"ST001\"]}").code());

        ToolResponse<Object> response = dispatcher.invoke("echo_student",
                "{\"caller_id\":\"ST001\",\"role\":\"teen\"}");

        assertEquals("ST001:none", response.data());
    }

    private ToolException errorFor(String toolName, String body) {
        return assertThrows(ToolException.class, () -> dispatcher.invoke(toolName, body));
    }

    /** Minimal tool: echoes the caller and the student_id argument, or "none" when absent. */
    private static final class EchoStudentTool implements Tool {

        @Override
        public String name() {
            return "echo_student";
        }

        @Override
        public String description() {
            return "Echoes the caller and the student_id argument; used only by dispatcher tests.";
        }

        @Override
        public ToolSchema schema() {
            return ToolSchemaBuilder.object()
                    .optionalString("student_id", "The student id to echo back.")
                    .build();
        }

        @Override
        public Object execute(Caller caller, ToolArgs args) {
            String studentId = args.optionalNonBlank("student_id");
            return caller.id() + ":" + (studentId == null ? "none" : studentId);
        }
    }
}
