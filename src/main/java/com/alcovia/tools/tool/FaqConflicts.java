package com.alcovia.tools.tool;

import com.alcovia.tools.model.FaqEntry;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Resolves FAQ entries that answer the same question with different text.
 *
 * <p>The source data contains two such pairs: the reschedule policy (F002 from 2025 and F017
 * from 2026) and the refund policy (F003 from 2025 and F018 from 2026). Showing both would let a
 * model pick the stale one, so for each question only the most recently updated entry is kept.
 * The question is the identity: punctuation and casing are ignored. When two entries share the
 * same updated date, the later faq id wins so the choice is deterministic.</p>
 */
public final class FaqConflicts {

    private FaqConflicts() {
    }

    /** Keeps only the newest entry for each distinct question, preserving first-seen order. */
    public static List<FaqEntry> latestPerQuestion(List<FaqEntry> faqs) {
        Map<String, FaqEntry> newestByQuestion = new LinkedHashMap<>();
        for (FaqEntry faq : faqs) {
            String key = FaqSearch.normalise(faq.question());
            FaqEntry current = newestByQuestion.get(key);
            if (current == null || isNewer(faq, current)) {
                newestByQuestion.put(key, faq);
            }
        }
        return List.copyOf(newestByQuestion.values());
    }

    private static boolean isNewer(FaqEntry candidate, FaqEntry current) {
        Optional<LocalDate> candidateDate = ToolDates.parseLogDate(candidate.updatedAt());
        Optional<LocalDate> currentDate = ToolDates.parseLogDate(current.updatedAt());
        if (candidateDate.isPresent() && currentDate.isPresent()) {
            int comparison = candidateDate.get().compareTo(currentDate.get());
            if (comparison != 0) {
                return comparison > 0;
            }
        } else if (candidateDate.isPresent() != currentDate.isPresent()) {
            return candidateDate.isPresent();
        }
        return candidate.faqId() != null
                && current.faqId() != null
                && candidate.faqId().compareTo(current.faqId()) > 0;
    }
}
