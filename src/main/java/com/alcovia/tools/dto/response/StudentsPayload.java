package com.alcovia.tools.dto.response;

import com.alcovia.tools.dto.view.StudentView;

import java.util.List;

/** The {@code data} block of a successful {@code list_students} response. */
public record StudentsPayload(List<StudentView> students) {

    public StudentsPayload {
        students = students == null ? List.of() : List.copyOf(students);
    }
}
