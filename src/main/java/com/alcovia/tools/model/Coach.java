package com.alcovia.tools.model;

import java.util.List;

public record Coach(
        String coachId,
        String name,
        String email,
        List<String> studentIds) {

    public Coach {
        studentIds = studentIds == null ? List.of() : List.copyOf(studentIds);
    }
}
