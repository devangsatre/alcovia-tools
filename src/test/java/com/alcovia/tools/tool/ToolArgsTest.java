package com.alcovia.tools.tool;

import com.alcovia.tools.error.ErrorCode;
import com.alcovia.tools.error.ToolException;
import com.alcovia.tools.support.TestData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The argument layer every tool reads through.
 *
 * <p>Arguments arrive as a JSON tree and every argument the tools accept is a string, so a
 * number, a boolean, an object or an array must be refused as {@code invalid_request} rather
 * than silently read as its text form. "I passed a number" and "I passed that number as text"
 * must not be the same call.</p>
 */
class ToolArgsTest {

    private final JsonMapper jsonMapper = TestData.jsonMapper();

    @Test
    void aStringArgumentIsReadAsWritten() {
        ToolArgs args = TestData.args("{\"student_id\":\"  ST001  \"}");

        assertEquals("ST001", args.requireString("student_id"));
        assertEquals("  ST001  ", args.optionalString("student_id"));
        assertEquals("ST001", args.optionalNonBlank("student_id"));
    }

    @Test
    void aNonStringArgumentIsRefusedInsteadOfBeingCoerced() {
        for (String value : List.of(
                "123", "12.5", "true", "false", "{}", "{\"id\":\"ST001\"}", "[\"ST001\"]")) {
            ToolArgs args = TestData.args("{\"student_id\":" + value + "}");

            ToolException optional = errorFor(() -> args.optionalString("student_id"));
            ToolException required = errorFor(() -> args.requireString("student_id"));

            assertEquals(ErrorCode.INVALID_REQUEST, optional.code(), "optionalString on " + value);
            assertTrue(optional.getMessage().contains("student_id"), "optionalString on " + value);
            assertEquals(ErrorCode.INVALID_REQUEST, required.code(), "requireString on " + value);
            assertTrue(required.getMessage().contains("student_id"), "requireString on " + value);
        }
    }

    @Test
    void aMissingOrNullArgumentIsAbsentRatherThanAnEmptyString() {
        ToolArgs args = TestData.args("{\"student_id\":null}");

        assertNull(args.optionalString("student_id"));
        assertNull(args.optionalNonBlank("student_id"));
        assertNull(args.optionalString("not_supplied"));
        assertEquals(ErrorCode.INVALID_REQUEST,
                errorFor(() -> args.requireString("student_id")).code());
    }

    @Test
    void aBlankRequiredArgumentIsAnInvalidRequestNamingIt() {
        ToolArgs args = TestData.args("{\"student_id\":\"   \"}");

        ToolException error = errorFor(() -> args.requireString("student_id"));

        assertEquals(ErrorCode.INVALID_REQUEST, error.code());
        assertTrue(error.getMessage().contains("student_id"));
        assertNull(args.optionalNonBlank("student_id"));
    }

    @Test
    void anUnknownArgumentIsRefusedRatherThanIgnored() {
        ToolArgs args = TestData.args("{\"student_id\":\"ST001\",\"limit\":5}");

        ToolException error = errorFor(() -> args.requireOnly("student_id"));

        assertEquals(ErrorCode.INVALID_REQUEST, error.code());
        assertTrue(error.getMessage().contains("limit"));
    }

    @Test
    void aScalarOrArrayArgsTreeIsNotAcceptedAsAnArgumentObject() {
        for (String tree : List.of("5", "12.5", "true", "\"ST001\"", "[\"ST001\"]")) {
            ToolException error = errorFor(() -> ToolArgs.read(jsonMapper, jsonMapper.readTree(tree)));

            assertEquals(ErrorCode.INVALID_REQUEST, error.code(), "args tree " + tree);
            assertTrue(error.getMessage().contains("args"), "args tree " + tree);
        }
    }

    @Test
    void aMissingOrNullArgsTreeIsNoArgumentsAtAll() {
        ToolArgs absent = ToolArgs.read(jsonMapper, null);
        ToolArgs jsonNull = ToolArgs.read(jsonMapper, jsonMapper.readTree("null"));
        ToolArgs emptyObject = ToolArgs.read(jsonMapper, jsonMapper.readTree("{}"));

        for (ToolArgs args : List.of(absent, jsonNull, emptyObject)) {
            assertNull(args.optionalString("student_id"));
            assertDoesNotThrow(() -> args.requireOnly("student_id"));
            assertEquals(ErrorCode.INVALID_REQUEST,
                    errorFor(() -> args.requireString("student_id")).code());
        }
    }

    private static ToolException errorFor(Executable action) {
        return assertThrows(ToolException.class, action);
    }
}
