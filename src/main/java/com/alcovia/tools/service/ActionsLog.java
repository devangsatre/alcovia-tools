package com.alcovia.tools.service;

import com.alcovia.tools.model.ActionLogEntry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The append-only record of successful action tool calls ({@code actions_log.jsonl}).
 *
 * <p>The file is JSON Lines: one JSON object per line, oldest first. Only successful calls
 * reach this class — a tool that refuses or fails is not recorded as a success. The log lives
 * outside the source datasets and is emptied by a reset, so a new run starts clean.</p>
 *
 * <p>Each append is a single write of one complete line, so the file never holds half a
 * record. The path is configurable ({@code alcovia.actions-log}, default
 * {@code actions_log.jsonl} in the working directory) so tests can point it at a temporary
 * file instead of the project root.</p>
 */
@Service
public class ActionsLog {

    private static final String LINE_SEPARATOR = "\n";

    private final Path file;
    private final JsonMapper jsonMapper;

    public ActionsLog(
            @Value("${alcovia.actions-log:actions_log.jsonl}") String filePath,
            JsonMapper jsonMapper) {
        this.file = Path.of(Objects.requireNonNull(filePath, "filePath"));
        this.jsonMapper = Objects.requireNonNull(jsonMapper, "jsonMapper");
    }

    /** The file this log writes to. */
    public Path file() {
        return file;
    }

    /**
     * Appends one record as a single JSON line.
     *
     * @throws UncheckedIOException when the line cannot be written; callers must treat the
     *                              action as not applied
     */
    public synchronized void append(ActionLogEntry entry) {
        Objects.requireNonNull(entry, "entry");
        String line = jsonMapper.writeValueAsString(entry) + LINE_SEPARATOR;
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(
                    file,
                    line,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.WRITE,
                    StandardOpenOption.APPEND);
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not append to " + file + ": " + ex.getMessage(), ex);
        }
    }

    /**
     * Empties the log. A log file that does not exist is left absent rather than created, so
     * a reset on a fresh service changes nothing on disk.
     */
    public synchronized void clear() {
        try {
            if (Files.exists(file)) {
                Files.writeString(
                        file,
                        "",
                        StandardCharsets.UTF_8,
                        StandardOpenOption.WRITE,
                        StandardOpenOption.TRUNCATE_EXISTING);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not clear " + file + ": " + ex.getMessage(), ex);
        }
    }

    /** Every record currently in the log, oldest first. */
    public synchronized List<ActionLogEntry> entries() {
        if (!Files.exists(file)) {
            return List.of();
        }
        try {
            List<ActionLogEntry> entries = new ArrayList<>();
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (!line.isBlank()) {
                    entries.add(jsonMapper.readValue(line, ActionLogEntry.class));
                }
            }
            return List.copyOf(entries);
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not read " + file + ": " + ex.getMessage(), ex);
        }
    }
}
