package com.alcovia.tools.service;

import com.alcovia.tools.dataset.SourceDataset;
import com.alcovia.tools.model.Coach;
import com.alcovia.tools.model.EscalationTask;
import com.alcovia.tools.model.FaqEntry;
import com.alcovia.tools.model.FeedbackEntry;
import com.alcovia.tools.model.MetaInfo;
import com.alcovia.tools.model.Parent;
import com.alcovia.tools.model.ProgressLog;
import com.alcovia.tools.model.Roadmap;
import com.alcovia.tools.model.Session;
import com.alcovia.tools.model.Student;
import com.alcovia.tools.state.RuntimeStateManager;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The read facade used by the tool services.
 *
 * <p>It reads the immutable {@link SourceDataset} and layers the current
 * {@link com.alcovia.tools.state.RuntimeState} on top for the stateful collections (sessions,
 * escalation tasks, feedback). Read-only datasets are always served straight from the source
 * snapshot, which is why a reset only has to discard the runtime state.</p>
 *
 * <p>Lookups are exact and case-sensitive. The source data has a few untidy values (for example
 * one progress-log row whose student id is lower case {@code st003}, and progress-log dates in
 * {@code dd/MM/yyyy}); those rows are returned verbatim and normalising them is a tool-level
 * decision made in a later phase, not a data-access one made here.</p>
 */
@Service
public class DataStore {

    private final SourceDataset source;
    private final RuntimeStateManager runtimeStates;

    public DataStore(SourceDataset source, RuntimeStateManager runtimeStates) {
        this.source = Objects.requireNonNull(source, "source");
        this.runtimeStates = Objects.requireNonNull(runtimeStates, "runtimeStates");
    }

    /** The assignment reference metadata (reference time and timezone come from meta.json). */
    public MetaInfo meta() {
        return source.meta();
    }

    public List<Student> students() {
        return source.students();
    }

    public Optional<Student> findStudent(String studentId) {
        return source.findStudent(studentId);
    }

    public List<Parent> parents() {
        return source.parents();
    }

    public Optional<Parent> findParent(String parentId) {
        return source.findParent(parentId);
    }

    public List<Coach> coaches() {
        return source.coaches();
    }

    public Optional<Coach> findCoach(String coachId) {
        return source.findCoach(coachId);
    }

    public Optional<Roadmap> findRoadmap(String studentId) {
        return source.findRoadmap(studentId);
    }

    /**
     * The coach assigned to a student, taken from the source relationships rather than from the
     * caller's claim: the student's own {@code coach_id} first, then the coach records that list
     * the student. Both directions are checked because the dataset is untidy; a student with no
     * coach in either direction has no assigned coach.
     */
    public Optional<Coach> coachFor(String studentId) {
        Optional<Student> student = findStudent(studentId);
        if (student.isEmpty()) {
            return Optional.empty();
        }
        Optional<Coach> assigned = findCoach(student.get().coachId());
        if (assigned.isPresent()) {
            return assigned;
        }
        return source.coaches().stream()
                .filter(coach -> coach.studentIds().contains(studentId))
                .findFirst();
    }

    public List<ProgressLog> progressLogs() {
        return source.progressLogs();
    }

    public List<FaqEntry> faqs() {
        return source.faqs();
    }

    /** Every session, with runtime changes applied on top of the source rows. */
    public List<Session> sessions() {
        Map<String, Session> merged = new LinkedHashMap<>();
        for (Session session : source.sessions()) {
            merged.put(session.sessionId(), session);
        }
        merged.putAll(runtimeStates.current().sessionOverrides());
        return List.copyOf(merged.values());
    }

    /** One session, with a runtime change taking precedence over the source row. */
    public Optional<Session> findSession(String sessionId) {
        if (sessionId == null) {
            return Optional.empty();
        }
        Session changed = runtimeStates.current().sessionOverrides().get(sessionId);
        return changed != null ? Optional.of(changed) : source.findSession(sessionId);
    }

    /** Every session of one student, merged with runtime changes (callers sort by start time). */
    public List<Session> sessionsFor(String studentId) {
        if (studentId == null) {
            return List.of();
        }
        return sessions().stream()
                .filter(session -> studentId.equals(session.studentId()))
                .toList();
    }

    /** Escalation tasks created so far in the current runtime state. */
    public List<EscalationTask> tasks() {
        return runtimeStates.current().tasks();
    }

    /** Feedback entries created so far in the current runtime state. */
    public List<FeedbackEntry> feedbacks() {
        return runtimeStates.current().feedbacks();
    }
}
