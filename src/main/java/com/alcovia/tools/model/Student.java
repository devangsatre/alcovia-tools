package com.alcovia.tools.model;

import java.util.List;

/**
 * A student as it appears in students.json. The phone number is internal data and is
 * never returned by any tool.
 */
public record Student(
        String studentId,
        String name,
        int grade,
        String coachId,
        List<String> parentIds,
        String status,
        String joinedOn,
        String phone) {

    public Student {
        parentIds = parentIds == null ? List.of() : List.copyOf(parentIds);
    }

    /** The student's display name with stray whitespace removed (the source data is untidy). */
    public String displayName() {
        return name == null ? "" : name.trim();
    }
}
