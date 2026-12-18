package com.alcovia.tools.controller;

import com.alcovia.tools.dto.ToolResponse;
import com.alcovia.tools.dto.response.ToolCatalogPayload;
import com.alcovia.tools.error.ToolException;
import com.alcovia.tools.tool.ToolCatalog;
import com.alcovia.tools.tool.ToolDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * The tool surface: {@code GET /tools} lists what a model may call and {@code POST /tools/<tool_name>}
 * is the HTTP entry point for every tool call.
 *
 * <p>The controller is intentionally thin. It reads the request body itself, as bytes decoded as
 * UTF-8, instead of letting Spring pick a message converter from the declared content type. That
 * matters twice: a malformed JSON body becomes an {@code invalid_request} tool error instead of a
 * framework 400 outside the standard envelope, and a JSON body is still parsed when the client did
 * not set {@code Content-Type: application/json} (the usual {@code curl -d} default is
 * {@code application/x-www-form-urlencoded}). Everything else is handed to
 * {@link ToolDispatcher}. Tool failures are thrown as
 * {@link com.alcovia.tools.error.ToolException} and rendered by the existing exception handler.</p>
 *
 * <p>{@code GET /tools} reads the definitions from {@link ToolCatalog}, which is built from the
 * same {@link com.alcovia.tools.tool.ToolRegistry} the dispatcher calls through, so a tool is
 * always advertised and callable together.</p>
 */
@RestController
@RequestMapping("/tools")
public class ToolController {

    private final ToolDispatcher dispatcher;
    private final ToolCatalog catalog;

    public ToolController(ToolDispatcher dispatcher, ToolCatalog catalog) {
        this.dispatcher = Objects.requireNonNull(dispatcher, "dispatcher");
        this.catalog = Objects.requireNonNull(catalog, "catalog");
    }

    /** Every registered tool with its name, description and argument JSON Schema. */
    @GetMapping
    public ToolResponse<ToolCatalogPayload> list() {
        return ToolResponse.success(new ToolCatalogPayload(catalog.definitions()));
    }

    @PostMapping("/{toolName}")
    public ToolResponse<Object> call(
            @PathVariable String toolName,
            HttpServletRequest request) {
        return dispatcher.invoke(toolName, readBody(request));
    }

    /** The raw request body as UTF-8 text; empty when the caller sent no body. */
    private static String readBody(HttpServletRequest request) {
        try {
            return new String(request.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw ToolException.invalidRequest("The request body could not be read");
        }
    }
}
