package com.alcovia.tools.dataset;

import com.alcovia.tools.model.Coach;
import com.alcovia.tools.model.FaqEntry;
import com.alcovia.tools.model.MetaInfo;
import com.alcovia.tools.model.Parent;
import com.alcovia.tools.model.ProgressLog;
import com.alcovia.tools.model.Roadmap;
import com.alcovia.tools.model.Session;
import com.alcovia.tools.model.Student;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Reads the original JSON datasets once, at startup, and never writes to them.
 *
 * <p>Files are opened read-only through {@link JsonMapper#readValue(Path, TypeReference)}.
 * The directory is configurable ({@code alcovia.data-dir}, default {@code data}) so the tests
 * and a packaged run can point at the assignment's data folder without copying it.</p>
 */
@Component
public class DatasetLoader {

    private static final String META_FILE = "meta.json";
    private static final String STUDENTS_FILE = "students.json";
    private static final String PARENTS_FILE = "parents.json";
    private static final String COACHES_FILE = "coaches.json";
    private static final String SESSIONS_FILE = "sessions.json";
    private static final String ROADMAPS_FILE = "roadmaps.json";
    private static final String PROGRESS_LOGS_FILE = "progress_logs.json";
    private static final String FAQS_FILE = "faqs.json";

    private final Path dataDirectory;
    private final JsonMapper jsonMapper;

    public DatasetLoader(
            @Value("${alcovia.data-dir:data}") String dataDirectory,
            JsonMapper jsonMapper) {
        this.dataDirectory = Path.of(dataDirectory);
        this.jsonMapper = jsonMapper;
    }

    /** Loads every dataset into one immutable snapshot, failing fast on any problem. */
    public SourceDataset load() {
        if (!Files.isDirectory(dataDirectory)) {
            throw new DatasetLoadingException(
                    "Data directory not found: " + dataDirectory.toAbsolutePath());
        }

        MetaInfo meta = readObject(META_FILE, MetaInfo.class);
        validateMeta(meta);

        return new SourceDataset(
                meta,
                readList(STUDENTS_FILE, new TypeReference<List<Student>>() {
                }),
                readList(PARENTS_FILE, new TypeReference<List<Parent>>() {
                }),
                readList(COACHES_FILE, new TypeReference<List<Coach>>() {
                }),
                readList(SESSIONS_FILE, new TypeReference<List<Session>>() {
                }),
                readList(ROADMAPS_FILE, new TypeReference<List<Roadmap>>() {
                }),
                readList(PROGRESS_LOGS_FILE, new TypeReference<List<ProgressLog>>() {
                }),
                readList(FAQS_FILE, new TypeReference<List<FaqEntry>>() {
                }));
    }

    private void validateMeta(MetaInfo meta) {
        try {
            meta.referenceTime();
            meta.zone();
        } catch (RuntimeException ex) {
            throw new DatasetLoadingException("meta.json is not usable: " + ex.getMessage(), ex);
        }
    }

    private <T> T readObject(String fileName, Class<T> type) {
        Path file = resolve(fileName);
        try {
            return jsonMapper.readValue(file, type);
        } catch (RuntimeException ex) {
            throw new DatasetLoadingException("Could not read " + fileName + ": " + ex.getMessage(), ex);
        }
    }

    private <T> List<T> readList(String fileName, TypeReference<List<T>> type) {
        Path file = resolve(fileName);
        try {
            List<T> values = jsonMapper.readValue(file, type);
            return values == null ? List.of() : values;
        } catch (RuntimeException ex) {
            throw new DatasetLoadingException("Could not read " + fileName + ": " + ex.getMessage(), ex);
        }
    }

    private Path resolve(String fileName) {
        Path file = dataDirectory.resolve(fileName);
        if (!Files.isRegularFile(file)) {
            throw new DatasetLoadingException("Missing dataset file: " + file.toAbsolutePath());
        }
        return file;
    }
}
