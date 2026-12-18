package com.alcovia.tools.dto.view;

import com.alcovia.tools.model.Milestone;

/** A roadmap milestone as returned by {@code get_roadmap}. */
public record MilestoneView(
        String milestoneId,
        String title,
        String status,
        String dueDate) {

    public static MilestoneView from(Milestone milestone) {
        return new MilestoneView(
                milestone.milestoneId(),
                milestone.title(),
                milestone.status(),
                milestone.dueDate());
    }
}
