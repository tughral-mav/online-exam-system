package com.exam.result;

import com.exam.examination.Exam;
import com.exam.examination.Question;
import com.exam.examination.QuestionType;
import com.exam.submission.Submission;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.Semaphore;

/**
 * Evaluates a submission asynchronously and produces its {@link ExamResult}.
 *
 * <p>How one submission flows through it:
 * <ol>
 *   <li>Every question is marked in its own {@link CompletableFuture} on the evaluation
 *       executor, so the questions of one paper are marked in parallel.</li>
 *   <li>{@code allOf(...)} waits for all of them without blocking a thread, then
 *       {@code thenApply} adds the marks up and turns them into a result.</li>
 * </ol>
 *
 * <p>A {@link Semaphore} caps how many answers are being scored at the same moment. With a
 * real AI marking service that cap stops the system from flooding it with requests.
 */
public class AnswerEvaluator {

    private final Map<QuestionType, AnswerScorer> scorers;
    private final ResultCalculator calculator;
    private final Executor executor;
    private final Semaphore scoringPermits;

    public AnswerEvaluator(Map<QuestionType, AnswerScorer> scorers, ResultCalculator calculator,
                           Executor executor, int maxConcurrentScoring) {
        this.scorers = new EnumMap<>(scorers);
        this.calculator = calculator;
        this.executor = executor;
        this.scoringPermits = new Semaphore(maxConcurrentScoring);
    }

    /** Evaluator with the default scorers: exact match for MCQs, keyword similarity for short answers. */
    public static AnswerEvaluator withDefaultScorers(ResultCalculator calculator, Executor executor,
                                                     int maxConcurrentScoring) {
        return new AnswerEvaluator(Map.of(
                QuestionType.MULTIPLE_CHOICE, new ExactMatchScorer(),
                QuestionType.SHORT_ANSWER, new KeywordSimilarityScorer()),
                calculator, executor, maxConcurrentScoring);
    }

    public CompletableFuture<ExamResult> evaluate(Submission submission, Exam exam) {
        // 1. Start marking every question at once; each future yields the marks for one question.
        List<CompletableFuture<Double>> questionMarks = exam.questions().stream()
                .map(question -> CompletableFuture.supplyAsync(
                        () -> mark(question, submission.answerTo(question.id())), executor))
                .toList();

        // 2. When all questions are marked, total them and calculate the result.
        return CompletableFuture.allOf(questionMarks.toArray(CompletableFuture[]::new))
                .thenApply(allMarked -> sumOf(questionMarks))
                .thenApply(obtained -> calculator.calculate(
                        submission.studentId(), exam.id(), obtained, exam.totalMarks()));
    }

    private double mark(Question question, String answer) {
        boolean acquired = false;
        try {
            scoringPermits.acquire(); // wait for a free scoring slot
            acquired = true;
            return question.marks() * scorerFor(question).score(question, answer);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CompletionException("Marking interrupted for question " + question.id(), e);
        } finally {
            if (acquired) { // release only a permit this thread actually holds
                scoringPermits.release();
            }
        }
    }

    private AnswerScorer scorerFor(Question question) {
        AnswerScorer scorer = scorers.get(question.type());
        if (scorer == null) {
            throw new IllegalStateException("No scorer configured for " + question.type());
        }
        return scorer;
    }

    /** Adds up question marks; every future is already complete here, so join() never waits. */
    private static double sumOf(List<CompletableFuture<Double>> questionMarks) {
        double total = questionMarks.stream().mapToDouble(CompletableFuture::join).sum();
        return Math.round(total * 100.0) / 100.0;
    }
}
