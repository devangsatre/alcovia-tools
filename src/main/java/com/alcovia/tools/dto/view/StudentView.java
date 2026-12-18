package com.alcovia.tools.dto.view;

import com.alcovia.tools.model.Student;

/**
 * A student as returned by the tools.
 *
 * <p>The internal fields of {@link Student} (the phone number, the parent ids) are not part
 * of this view, so they cannot leak through a tool response.</p>
 */
public record StudentView(
        String studentId,
        String name,
        int grade,
        String coachId,
        String status) {

    public static StudentView from(Student student) {
        return new StudentView(
                student.studentId(),
                student.displayName(),
                student.grade(),
                student.coachId(),
                student.status());
    }
}
