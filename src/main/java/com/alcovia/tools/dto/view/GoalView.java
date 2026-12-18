package com.alcovia.tools.dto.view;

import com.alcovia.tools.model.Goal;

import java.util.List;

/** A roadmap goal with its milestones, as returned by {@code get_roadmap}. */
public record GoalView(
        String goalId,
        String title,
        List<MilestoneView> milestones) {

    public GoalView {
        milestones = milestones == null ? List.of() : List.copyOf(milestones);
    }

    public static GoalView from(Goal goal) {
        return new GoalView(
                goal.goalId(),
                goal.title(),
                goal.milestones().stream().map(MilestoneView::from).toList());
    }
}
