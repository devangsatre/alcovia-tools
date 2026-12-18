package com.alcovia.tools.dto.response;

import com.alcovia.tools.dto.view.GoalView;
import com.alcovia.tools.model.Roadmap;

import java.util.List;

/** The {@code data} block of a successful {@code get_roadmap} response. */
public record RoadmapPayload(
        String studentId,
        String updatedAt,
        List<GoalView> goals) {

    public RoadmapPayload {
        goals = goals == null ? List.of() : List.copyOf(goals);
    }

    public static RoadmapPayload from(Roadmap roadmap) {
        return new RoadmapPayload(
                roadmap.studentId(),
                roadmap.updatedAt(),
                roadmap.goals().stream().map(GoalView::from).toList());
    }
}
