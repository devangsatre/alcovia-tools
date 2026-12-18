package com.alcovia.tools.tool;

import com.alcovia.tools.model.FaqEntry;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Keyword relevance for FAQ entries.
 *
 * <p>The search is deliberately simple and explainable: the query is normalised, split into
 * words, and each word scores when it matches a word in the question (weight 3), the answer
 * (weight 1) or the category (weight 1). A word matches itself or a shared prefix of at least
 * four characters, so {@code session} finds {@code sessions} and {@code pause} finds
 * {@code paused} without a stemmer library. An exact phrase match earns a bonus. Entries that
 * score nothing are never returned, and entries that score far below the best match are dropped
 * so a single passing word does not pad the answer with unrelated entries.</p>
 */
public final class FaqSearch {

    private static final int QUESTION_WEIGHT = 3;
    private static final int ANSWER_WEIGHT = 1;
    private static final int CATEGORY_WEIGHT = 1;
    private static final int PHRASE_BONUS = 5;
    private static final int MIN_PREFIX_LENGTH = 4;
    private static final int MIN_TOKEN_LENGTH = 2;

    /** Relative cut-off: an entry is kept when its score is at least half of the best score. */
    private static final int KEEP_RATIO_DENOMINATOR = 2;

    private FaqSearch() {
    }

    /**
     * Ranks the entries that match the query.
     *
     * @return matching entries, best match first; empty when nothing matches
     */
    public static List<FaqEntry> search(List<FaqEntry> candidates, String query) {
        String normalisedQuery = normalise(query);
        List<String> queryTokens = tokenSet(normalisedQuery);
        if (queryTokens.isEmpty()) {
            return List.of();
        }

        List<ScoredFaq> scored = new ArrayList<>();
        for (FaqEntry faq : candidates) {
            int score = score(faq, normalisedQuery, queryTokens);
            if (score > 0) {
                scored.add(new ScoredFaq(faq, score));
            }
        }
        if (scored.isEmpty()) {
            return List.of();
        }

        int bestScore = scored.stream().mapToInt(ScoredFaq::score).max().orElse(0);
        return scored.stream()
                .filter(candidate -> candidate.score() * KEEP_RATIO_DENOMINATOR >= bestScore)
                .sorted(Comparator.comparingInt(ScoredFaq::score).reversed()
                        .thenComparing((left, right) -> compareUpdatedAt(right.faq(), left.faq()))
                        .thenComparing(candidate -> candidate.faq().faqId()))
                .map(ScoredFaq::faq)
                .toList();
    }

    /** True when the query contains at least one word worth searching for. */
    public static boolean hasSearchableWords(String query) {
        return !tokenSet(normalise(query)).isEmpty();
    }

    /** Lower-cases, replaces punctuation with spaces and collapses runs of whitespace. */
    public static String normalise(String value) {
        if (value == null) {
            return "";
        }
        return value.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
    }

    private static int score(FaqEntry faq, String normalisedQuery, List<String> queryTokens) {
        List<String> questionTokens = tokenSet(normalise(faq.question()));
        List<String> answerTokens = tokenSet(normalise(faq.answer()));
        List<String> categoryTokens = tokenSet(normalise(faq.category()));

        int score = 0;
        for (String token : queryTokens) {
            if (matchesAny(questionTokens, token)) {
                score += QUESTION_WEIGHT;
            }
            if (matchesAny(answerTokens, token)) {
                score += ANSWER_WEIGHT;
            }
            if (matchesAny(categoryTokens, token)) {
                score += CATEGORY_WEIGHT;
            }
        }
        if (score == 0) {
            return 0;
        }
        if (normalise(faq.question()).contains(normalisedQuery)
                || normalise(faq.answer()).contains(normalisedQuery)) {
            score += PHRASE_BONUS;
        }
        return score;
    }

    private static List<String> tokenSet(String normalisedText) {
        if (normalisedText.isBlank()) {
            return List.of();
        }
        Set<String> tokens = new LinkedHashSet<>();
        for (String token : normalisedText.split(" ")) {
            if (token.length() >= MIN_TOKEN_LENGTH && !FaqStopWords.WORDS.contains(token)) {
                tokens.add(token);
            }
        }
        return List.copyOf(tokens);
    }

    private static boolean matchesAny(List<String> entryTokens, String queryToken) {
        for (String entryToken : entryTokens) {
            if (tokenMatches(queryToken, entryToken)) {
                return true;
            }
        }
        return false;
    }

    private static boolean tokenMatches(String queryToken, String entryToken) {
        if (queryToken.equals(entryToken)) {
            return true;
        }
        int shorterLength = Math.min(queryToken.length(), entryToken.length());
        if (shorterLength < MIN_PREFIX_LENGTH) {
            return false;
        }
        return queryToken.startsWith(entryToken) || entryToken.startsWith(queryToken);
    }

    /** Newer {@code updated_at} first; an unreadable or missing date sorts last. */
    private static int compareUpdatedAt(FaqEntry left, FaqEntry right) {
        Optional<LocalDate> leftDate = ToolDates.parseLogDate(left.updatedAt());
        Optional<LocalDate> rightDate = ToolDates.parseLogDate(right.updatedAt());
        return Comparator
                .<LocalDate>nullsLast(Comparator.naturalOrder())
                .compare(leftDate.orElse(null), rightDate.orElse(null));
    }

    private record ScoredFaq(FaqEntry faq, int score) {
    }
}
