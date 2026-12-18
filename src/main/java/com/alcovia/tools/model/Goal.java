package com.alcovia.tools.model;

import java.util.List;

/** One roadmap goal, holding its milestones. */
public record Goal(
        String goalId,
        String title,
        List<Milestone> milestones) {

    public Goal {
        milestones = milestones == null ? List.of() : List.copyOf(milestones);
    }
}
