package com.alcovia.tools.state;

import com.alcovia.tools.model.EscalationTask;
import com.alcovia.tools.model.FeedbackEntry;
import com.alcovia.tools.model.Session;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * The mutable layer that sits on top of the read-only source datasets.
 *
 * <p>Nothing here is ever written back to the JSON files. A successful tool action is recorded
 * in this object, and a reset throws the whole object away, so the source data is always the
 * clean baseline.</p>
 *
 * <p>Only sessions, escalation tasks and feedback can change: those are the stateful tool
 * actions. Everything else (students, parents, coaches, roadmaps, progress logs, FAQs) is
 * read-only source data and is never copied in here.</p>
 *
 * <p>Access is synchronised: concurrent callers must not lose an override or reuse an id.</p>
 */
public final class RuntimeState {

    private static final String TASK_ID_FORMAT = "T-%04d";
    private static final String FEEDBACK_ID_FORMAT = "FB-%04d";

    private final Map<String, Session> sessionOverrides = new LinkedHashMap<>();
    private final List<EscalationTask> tasks = new ArrayList<>();
    private final List<FeedbackEntry> feedbacks = new ArrayList<>();
    private int taskSequence;
    private int feedbackSequence;

    /** Records a session change. The stored value replaces the source session of the same id. */
    public synchronized Session overrideSession(Session session) {
        Objects.requireNonNull(session, "session");
        if (session.sessionId() == null || session.sessionId().isBlank()) {
            throw new IllegalArgumentException("A session override needs a session_id");
        }
        sessionOverrides.put(session.sessionId(), session);
        return session;
    }

    /** The changed sessions, keyed by session id. */
    public synchronized Map<String, Session> sessionOverrides() {
        return Map.copyOf(sessionOverrides);
    }

    /** Creates an escalation task with the next task id. */
    public synchronized EscalationTask createTask(
            String studentId,
            String coachId,
            String reason,
            String summary,
            String createdAt) {
        taskSequence++;
        EscalationTask task = new EscalationTask(
                String.format(Locale.ROOT, TASK_ID_FORMAT, taskSequence),
                studentId,
                coachId,
                reason,
                summary,
                createdAt);
        tasks.add(task);
        return task;
    }

    /** Creates a feedback entry with the next feedback id. */
    public synchronized FeedbackEntry createFeedback(String studentId, String text, String createdAt) {
        feedbackSequence++;
        FeedbackEntry feedback = new FeedbackEntry(
                String.format(Locale.ROOT, FEEDBACK_ID_FORMAT, feedbackSequence),
                studentId,
                text,
                createdAt);
        feedbacks.add(feedback);
        return feedback;
    }

    /**
     * Removes a task that was just created and rewinds the id sequence when it was the latest
     * one. An action tool calls this when the action cannot be written to the action log, so the
     * runtime state never holds an action that was not recorded.
     */
    public synchronized boolean removeTask(String taskId) {
        if (taskId == null) {
            return false;
        }
        int lastIndex = tasks.size() - 1;
        if (lastIndex >= 0 && taskId.equals(tasks.get(lastIndex).taskId())) {
            tasks.remove(lastIndex);
            taskSequence--;
            return true;
        }
        return tasks.removeIf(task -> taskId.equals(task.taskId()));
    }

    /**
     * Removes a feedback entry that was just created and rewinds the id sequence when it was the
     * latest one. Used the same way as {@link #removeTask(String)}.
     */
    public synchronized boolean removeFeedback(String feedbackId) {
        if (feedbackId == null) {
            return false;
        }
        int lastIndex = feedbacks.size() - 1;
        if (lastIndex >= 0 && feedbackId.equals(feedbacks.get(lastIndex).feedbackId())) {
            feedbacks.remove(lastIndex);
            feedbackSequence--;
            return true;
        }
        return feedbacks.removeIf(feedback -> feedbackId.equals(feedback.feedbackId()));
    }

    public synchronized List<EscalationTask> tasks() {
        return List.copyOf(tasks);
    }

    public synchronized List<FeedbackEntry> feedbacks() {
        return List.copyOf(feedbacks);
    }
}
