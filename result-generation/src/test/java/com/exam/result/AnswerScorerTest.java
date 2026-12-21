package com.exam.result;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.exam.examination.Question;
import java.util.List;
import org.junit.jupiter.api.Test;

class AnswerScorerTest {

    private final Question mcq = Question.multipleChoice("Q1", "Which lock allows many readers?", List.of("A", "B", "C", "D"), "B", 2);
    private final Question shortAnswer = Question.shortAnswer("Q2", "What does a semaphore do?",
            "limits concurrent access to shared resource", 4);

    @Test
    void exactMatchIgnoresCaseAndSpaces() {
        assertEquals(1.0, new ExactMatchScorer().score(mcq, "  b "));
        assertEquals(0.0, new ExactMatchScorer().score(mcq, "C"));
    }

    @Test
    void fullKeywordCoverageEarnsFullScore() {
        double score = new KeywordSimilarityScorer()
                .score(shortAnswer, "It limits concurrent access to a shared resource.");

        assertEquals(1.0, score);
    }

    @Test
    void partialKeywordCoverageEarnsPartialScore() {
        // model key terms: limits, concurrent, access, shared, resource -> 2 of 5 present
        double score = new KeywordSimilarityScorer().score(shortAnswer, "controls concurrent access");

        assertEquals(0.4, score, 1e-9);
    }

    @Test
    void fillerWordsEarnNothing() {
        assertEquals(0.0, new KeywordSimilarityScorer().score(shortAnswer, "the a is of to"));
    }

    @Test
    void blankAnswerEarnsNothing() {
        assertEquals(0.0, new KeywordSimilarityScorer().score(shortAnswer, ""));
    }
}
