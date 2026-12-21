package com.exam.result;

import com.exam.examination.Question;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Automated marking of short written answers by keyword similarity to the model answer.
 *
 * <p>The score is the share of the model answer's key terms that appear in the student's
 * answer. For example, if the model answer has the key terms {cohesion, related, responsibilities}
 * and the student mentions two of them, the score is 2/3. Common filler words ("the", "is"...)
 * are ignored so they cannot earn marks. It is a lightweight stand-in for an AI marker and
 * plugs into the same {@link AnswerScorer} interface.
 */
public class KeywordSimilarityScorer implements AnswerScorer {

    private static final Set<String> FILLER_WORDS = Set.of(
            "a", "an", "and", "are", "as", "at", "be", "by", "for", "from", "how", "in", "is", "it",
            "its", "of", "on", "or", "that", "the", "to", "what", "when", "which", "with");

    @Override
    public double score(Question question, String answer) {
        Set<String> expectedTerms = keyTerms(question.modelAnswer());
        if (expectedTerms.isEmpty()) {
            return 0.0;
        }
        Set<String> givenTerms = keyTerms(answer);
        long matched = expectedTerms.stream().filter(givenTerms::contains).count();
        return (double) matched / expectedTerms.size();
    }

    /** Lower-cased words of the text, without punctuation or filler words. */
    private static Set<String> keyTerms(String text) {
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+"))
                .filter(word -> !word.isEmpty())
                .filter(word -> !FILLER_WORDS.contains(word))
                .collect(Collectors.toSet());
    }
}
