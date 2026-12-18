package com.alcovia.tools.dataset;

import com.alcovia.tools.model.Coach;
import com.alcovia.tools.model.FaqEntry;
import com.alcovia.tools.model.MetaInfo;
import com.alcovia.tools.model.Parent;
import com.alcovia.tools.model.ProgressLog;
import com.alcovia.tools.model.Roadmap;
import com.alcovia.tools.model.Session;
import com.alcovia.tools.model.Student;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * An immutable snapshot of the source JSON datasets.
 *
 * <p>Nothing in the application may change this object: it is the read-only baseline that the
 * mutable {@link com.alcovia.tools.state.RuntimeState} is layered on top of, and a reset simply
 * discards the runtime layer and reads this baseline again.</p>
 *
 * <p>Rows are indexed by their identity field. A duplicate row with identical content is
 * collapsed (sessions.json repeats S057); a duplicate row with different content is a data
 * error and stops loading, because silently picking one of two conflicting rows would hide a
 * real problem.</p>
 */
public final class SourceDataset {

    private final MetaInfo meta;
    private final List<Student> students;
    private final List<Parent> parents;
    private final List<Coach> coaches;
    private final List<Session> sessions;
    private final List<Roadmap> roadmaps;
    private final List<ProgressLog> progressLogs;
    private final List<FaqEntry> faqs;
    private final Map<String, Student> studentsById;
    private final Map<String, Parent> parentsById;
    private final Map<String, Coach> coachesById;
    private final Map<String, Session> sessionsById;
    private final Map<String, Roadmap> roadmapsByStudentId;

    public SourceDataset(
            MetaInfo meta,
            List<Student> students,
            List<Parent> parents,
            List<Coach> coaches,
            List<Session> sessions,
            List<Roadmap> roadmaps,
            List<ProgressLog> progressLogs,
            List<FaqEntry> faqs) {

        this.meta = Objects.requireNonNull(meta, "meta");

        Index<Student> studentIndex = Index.of("students.json", students, Student::studentId);
        Index<Parent> parentIndex = Index.of("parents.json", parents, Parent::parentId);
        Index<Coach> coachIndex = Index.of("coaches.json", coaches, Coach::coachId);
        Index<Session> sessionIndex = Index.of("sessions.json", sessions, Session::sessionId);
        Index<Roadmap> roadmapIndex = Index.of("roadmaps.json", roadmaps, Roadmap::studentId);

        this.students = studentIndex.values();
        this.studentsById = studentIndex.byId();
        this.parents = parentIndex.values();
        this.parentsById = parentIndex.byId();
        this.coaches = coachIndex.values();
        this.coachesById = coachIndex.byId();
        this.sessions = sessionIndex.values();
        this.sessionsById = sessionIndex.byId();
        this.roadmaps = roadmapIndex.values();
        this.roadmapsByStudentId = roadmapIndex.byId();
        this.progressLogs = List.copyOf(Objects.requireNonNull(progressLogs, "progressLogs"));
        this.faqs = List.copyOf(Objects.requireNonNull(faqs, "faqs"));
    }

    public MetaInfo meta() {
        return meta;
    }

    public List<Student> students() {
        return students;
    }

    public List<Parent> parents() {
        return parents;
    }

    public List<Coach> coaches() {
        return coaches;
    }

    public List<Session> sessions() {
        return sessions;
    }

    public List<Roadmap> roadmaps() {
        return roadmaps;
    }

    public List<ProgressLog> progressLogs() {
        return progressLogs;
    }

    public List<FaqEntry> faqs() {
        return faqs;
    }

    public Optional<Student> findStudent(String studentId) {
        return lookUp(studentsById, studentId);
    }

    public Optional<Parent> findParent(String parentId) {
        return lookUp(parentsById, parentId);
    }

    public Optional<Coach> findCoach(String coachId) {
        return lookUp(coachesById, coachId);
    }

    public Optional<Session> findSession(String sessionId) {
        return lookUp(sessionsById, sessionId);
    }

    public Optional<Roadmap> findRoadmap(String studentId) {
        return lookUp(roadmapsByStudentId, studentId);
    }

    private static <T> Optional<T> lookUp(Map<String, T> index, String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(index.get(id));
    }

    /** A list of rows paired with the same rows indexed by their identity field. */
    private record Index<T>(List<T> values, Map<String, T> byId) {

        static <T> Index<T> of(String sourceName, List<T> rows, Function<T, String> idOf) {
            if (rows == null) {
                throw new DatasetLoadingException(sourceName + " is empty or missing");
            }
            Map<String, T> byId = new LinkedHashMap<>();
            for (T row : rows) {
                String id = idOf.apply(row);
                if (id == null || id.isBlank()) {
                    throw new DatasetLoadingException(sourceName + " contains a row without an id");
                }
                T existing = byId.putIfAbsent(id, row);
                if (existing != null && !existing.equals(row)) {
                    throw new DatasetLoadingException(
                            sourceName + " contains two different rows for id " + id);
                }
            }
            return new Index<>(List.copyOf(byId.values()), Collections.unmodifiableMap(byId));
        }
    }
}
