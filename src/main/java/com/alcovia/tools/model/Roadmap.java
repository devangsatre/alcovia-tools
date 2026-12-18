package com.alcovia.tools.model;

import java.util.List;

/** A student's roadmap as it appears in roadmaps.json (one roadmap per student). */
public record Roadmap(
        String studentId,
        String updatedAt,
        List<Goal> goals) {

    public Roadmap {
        goals = goals == null ? List.of() : List.copyOf(goals);
    }
}
