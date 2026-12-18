package com.alcovia.tools.auth;

import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.Coach;
import com.alcovia.tools.model.Parent;
import com.alcovia.tools.model.Role;
import com.alcovia.tools.model.Student;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The access relationships taken from the actual student, parent and coach records.
 *
 * <p>The graph is built once from the source datasets and never changes: a caller is linked to
 * a student only through the data, never through the shape of the id. One direction is not
 * trusted over the other (a student lists its parents and a parent lists its students), so both
 * sides are merged: either record asserting the relationship counts.</p>
 */
public final class AccessGraph {

    private final Map<Caller, Set<String>> studentsByCaller;

    private AccessGraph(Map<Caller, Set<String>> studentsByCaller) {
        this.studentsByCaller = studentsByCaller;
    }

    /** Builds the graph from the three relationship-bearing datasets. */
    public static AccessGraph from(List<Student> students, List<Parent> parents, List<Coach> coaches) {
        Map<Caller, Set<String>> links = new HashMap<>();

        for (Student student : students) {
            String studentId = student.studentId();
            link(links, new Caller(studentId, Role.TEEN), studentId);
            for (String parentId : student.parentIds()) {
                link(links, new Caller(parentId, Role.PARENT), studentId);
            }
            link(links, new Caller(student.coachId(), Role.COACH), studentId);
        }
        for (Parent parent : parents) {
            for (String studentId : parent.studentIds()) {
                link(links, new Caller(parent.parentId(), Role.PARENT), studentId);
            }
        }
        for (Coach coach : coaches) {
            for (String studentId : coach.studentIds()) {
                link(links, new Caller(coach.coachId(), Role.COACH), studentId);
            }
        }

        Map<Caller, Set<String>> frozen = new HashMap<>();
        links.forEach((caller, studentIds) -> frozen.put(caller, Set.copyOf(studentIds)));
        return new AccessGraph(Collections.unmodifiableMap(frozen));
    }

    private static void link(Map<Caller, Set<String>> links, Caller caller, String studentId) {
        if (caller.id() == null || caller.id().isBlank()
                || caller.role() == null
                || studentId == null || studentId.isBlank()) {
            return;
        }
        links.computeIfAbsent(caller, key -> new LinkedHashSet<>()).add(studentId);
    }

    /** True when the caller is related to the student through the source data. */
    public boolean canAccess(Caller caller, String studentId) {
        if (caller == null || caller.role() == null || studentId == null) {
            return false;
        }
        Set<String> studentIds = studentsByCaller.get(caller);
        return studentIds != null && studentIds.contains(studentId);
    }

    /** Every student the caller is related to (used by list-style tools). */
    public Set<String> accessibleStudentIds(Caller caller) {
        if (caller == null || caller.role() == null) {
            return Set.of();
        }
        return studentsByCaller.getOrDefault(caller, Set.of());
    }
}
