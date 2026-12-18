package com.alcovia.tools.auth;

import com.alcovia.tools.error.ToolException;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.Session;
import com.alcovia.tools.service.DataStore;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.Set;

/**
 * The single place where "may this caller reach this student?" is decided.
 *
 * <p>Every tool that takes a student, a session or anything attached to a student goes through
 * this service, so access rules exist once instead of being re-implemented per tool.</p>
 *
 * <p>Failure order is deliberate: an unknown student is {@code not_found}, a known student the
 * caller is not related to is {@code forbidden}, and a missing student id is
 * {@code invalid_request}. That is the only combination that lets a caller tell "I typed the
 * wrong id" apart from "that student is not mine".</p>
 */
@Service
public class AuthorizationService {

    private final DataStore dataStore;
    private final AccessGraph accessGraph;

    public AuthorizationService(DataStore dataStore) {
        this.dataStore = Objects.requireNonNull(dataStore, "dataStore");
        this.accessGraph = AccessGraph.from(
                dataStore.students(), dataStore.parents(), dataStore.coaches());
    }

    /** True when the caller is related to the student through the source data. */
    public boolean canAccessStudent(Caller caller, String studentId) {
        return accessGraph.canAccess(caller, studentId);
    }

    /** Every student the caller may see; used by the list-style tools. */
    public Set<String> accessibleStudentIds(Caller caller) {
        return accessGraph.accessibleStudentIds(caller);
    }

    /**
     * True only when the caller id exists as a person of the claimed role in the source data.
     *
     * <p>Relationship checks alone are enough for student-scoped tools, but a caller with no
     * student is still somebody: an invented coach id must not be treated as staff just because
     * no relationship check failed.</p>
     */
    public boolean isKnownCaller(Caller caller) {
        if (caller == null || caller.id() == null || caller.id().isBlank() || caller.role() == null) {
            return false;
        }
        return switch (caller.role()) {
            case TEEN -> dataStore.findStudent(caller.id()).isPresent();
            case PARENT -> dataStore.findParent(caller.id()).isPresent();
            case COACH -> dataStore.findCoach(caller.id()).isPresent();
        };
    }

    /**
     * Enforces that the caller is an identified person in the source data.
     *
     * @throws ToolException {@code forbidden} when the caller is missing or unknown
     */
    public void requireKnownCaller(Caller caller) {
        requireCaller(caller);
        if (!isKnownCaller(caller)) {
            throw ToolException.forbidden(
                    "Caller " + caller.id() + " is not a known " + caller.role().value());
        }
    }

    /**
     * Enforces access to one student.
     *
     * @throws ToolException {@code forbidden}, {@code not_found} or {@code invalid_request}
     */
    public void requireStudentAccess(Caller caller, String studentId) {
        requireCaller(caller);
        if (studentId == null || studentId.isBlank()) {
            throw ToolException.invalidRequest("A student_id is required");
        }
        if (dataStore.findStudent(studentId).isEmpty()) {
            throw ToolException.notFound("No student with id " + studentId);
        }
        if (!accessGraph.canAccess(caller, studentId)) {
            throw ToolException.forbidden(
                    "Caller " + caller.id() + " may not access student " + studentId);
        }
    }

    /**
     * Enforces access to the student a session belongs to, without naming that student.
     *
     * <p>The caller asked for a session id, never for a student id, so echoing the session's
     * student in the refusal would tell an unrelated caller whose session it is. The refusal
     * names only the session the caller asked about.</p>
     *
     * @throws ToolException {@code forbidden} when the caller may not reach the session's student
     */
    public void requireSessionAccess(Caller caller, Session session) {
        Objects.requireNonNull(session, "session");
        requireCaller(caller);
        if (!accessGraph.canAccess(caller, session.studentId())) {
            throw ToolException.forbidden(
                    "Caller " + caller.id() + " may not access session " + session.sessionId());
        }
    }

    private static void requireCaller(Caller caller) {
        if (caller == null
                || caller.id() == null
                || caller.id().isBlank()
                || caller.role() == null) {
            throw ToolException.forbidden("The caller is not identified");
        }
    }
}
