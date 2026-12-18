package com.alcovia.tools.model;

/** A roadmap milestone and its calendar state. */
public record Milestone(
        String milestoneId,
        String title,
        String status,
        String dueDate) {
}
