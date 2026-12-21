package com.exam.result;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.exam.examination.Exam;
import com.exam.examination.Question;
import com.exam.examination.QuestionType;
import com.exam.submission.Submission;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class AnswerEvaluatorTest {

    private static final Instant OPENS = Instant.parse("2026-12-21T09:00:00Z");

    private final ExecutorService executor = Executors.newFixedThreadPool(8);
    private final Exam exam = new Exam("SE423", "Software Construction", List.of(
            Question.multipleChoice("Q1", "Pick B", List.of("A", "B", "C", "D"), "B", 4),
            Question.multipleChoice("Q2", "Pick D", List.of("A", "B", "C", "D"), "D", 4),
            Question.shortAnswer("Q3", "Define a semaphore", "limits concurrent access", 2)),
            OPENS, OPENS.plusSeconds(3600));

    @AfterEach
    void shutDown() {
        executor.shutdownNow();
    }

    private static Submission submission(Map<String, String> answers) {
        return new Submission("sub-1", "S1", "SE423", answers, OPENS);
    }

    @Test
    void evaluatesAllQuestionsAndCalculatesResult() throws Exception {
        AnswerEvaluator evaluator = AnswerEvaluator.withDefaultScorers(new ResultCalculator(), executor, 4);

        ExamResult result = evaluator.evaluate(submission(Map.of(
                "Q1", "B", "Q2", "A", "Q3", "it limits concurrent access")), exam)
                .get(5, TimeUnit.SECONDS);

        assertEquals(6.0, result.obtainedMarks()); // 4 + 0 + 2
        assertEquals(10, result.totalMarks());
        assertEquals(60.0, result.percentage());
        assertEquals(Grade.C, result.grade());
    }

    @Test
    void unansweredQuestionsScoreZero() throws Exception {
        AnswerEvaluator evaluator = AnswerEvaluator.withDefaultScorers(new ResultCalculator(), executor, 4);

        ExamResult result = evaluator.evaluate(submission(Map.of()), exam).get(5, TimeUnit.SECONDS);

        assertEquals(0.0, result.obtainedMarks());
        assertEquals(Grade.F, result.grade());
    }

    @Test
    void semaphoreCapsConcurrentScoring() throws Exception {
        int cap = 2;
        AtomicInteger active = new AtomicInteger();
        AtomicInteger peak = new AtomicInteger();
        AnswerScorer slowScorer = (question, answer) -> {
            peak.accumulateAndGet(active.incrementAndGet(), Math::max);
            sleepQuietly(20);
            active.decrementAndGet();
            return 1.0;
        };
        AnswerEvaluator evaluator = new AnswerEvaluator(Map.of(
                QuestionType.MULTIPLE_CHOICE, slowScorer, QuestionType.SHORT_ANSWER, slowScorer),
                new ResultCalculator(), executor, cap);

        List<CompletableFuture<ExamResult>> evaluations = IntStream.range(0, 10)
                .mapToObj(i -> evaluator.evaluate(submission(Map.of()), exam))
                .toList();
        CompletableFuture.allOf(evaluations.toArray(CompletableFuture[]::new)).get(10, TimeUnit.SECONDS);

        assertTrue(peak.get() <= cap, "peak concurrent scoring was " + peak.get());
    }

    @Test
    void scorerFailureCompletesFutureExceptionally() {
        AnswerScorer broken = (question, answer) -> {
            throw new IllegalStateException("marking service unavailable");
        };
        AnswerEvaluator evaluator = new AnswerEvaluator(Map.of(
                QuestionType.MULTIPLE_CHOICE, broken, QuestionType.SHORT_ANSWER, broken),
                new ResultCalculator(), executor, 2);

        CompletableFuture<ExamResult> future = evaluator.evaluate(submission(Map.of()), exam);

        ExecutionException error = assertThrows(ExecutionException.class, () -> future.get(5, TimeUnit.SECONDS));
        assertInstanceOf(IllegalStateException.class, error.getCause());
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
