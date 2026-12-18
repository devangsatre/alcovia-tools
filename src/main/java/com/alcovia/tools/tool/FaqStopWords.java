package com.alcovia.tools.tool;

import java.util.Set;

/**
 * Words that carry no search signal on their own: articles, pronouns, auxiliaries and the
 * question words that appear in almost every FAQ question.
 *
 * <p>A query made up only of these words has nothing to match against, which is why
 * {@link FaqSearch#hasSearchableWords(String)} can answer "ask a more specific question"
 * instead of matching every entry.</p>
 */
final class FaqStopWords {

    static final Set<String> WORDS = Set.of(
            "a", "an", "the", "is", "are", "was", "were", "be", "been", "being", "am",
            "do", "does", "did", "doing", "have", "has", "had",
            "i", "me", "my", "we", "our", "you", "your", "it", "its",
            "this", "that", "these", "those",
            "of", "to", "in", "on", "at", "for", "with", "about", "from", "by", "as",
            "and", "or", "but", "if", "then", "than", "so", "not", "no", "yes",
            "can", "could", "should", "would", "will", "shall", "may", "might", "must",
            "how", "what", "when", "where", "which", "who", "whom", "whose", "why",
            "there", "here", "get", "got", "any", "some", "please", "tell", "s",
            "know", "need", "want", "much", "many");

    private FaqStopWords() {
    }
}
