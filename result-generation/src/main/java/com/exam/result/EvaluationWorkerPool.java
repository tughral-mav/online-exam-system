package com.exam.result;

import com.exam.examination.Exam;
import com.exam.examination.ExamCatalog;
import com.exam.submission.Submission;
import com.exam.submission.SubmissionQueue;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The consumer side of the producer-consumer pipeline.
 *
 * <p>A fixed pool of worker threads repeatedly takes the next submission from the
 * {@link SubmissionQueue}, evaluates it asynchronously and records the result. Workers stop
 * when the queue is closed and empty, so every accepted submission gets a result.
 */
public class EvaluationWorkerPool {

    private static final Logger LOG = Logger.getLogger(EvaluationWorkerPool.class.getName());

    private final SubmissionQueue queue;
    private final ExamCatalog exams;
    private final AnswerEvaluator evaluator;
    private final ResultRepository results;
    private final ExecutorService workers;
    private final int workerCount;
    private final AtomicInteger failedEvaluations = new AtomicInteger();
    private final Map<String, AtomicInteger> processedByWorker = new ConcurrentHashMap<>();

    public EvaluationWorkerPool(SubmissionQueue queue, ExamCatalog exams, AnswerEvaluator evaluator,
                                ResultRepository results, int workerCount) {
        this.queue = queue;
        this.exams = exams;
        this.evaluator = evaluator;
        this.results = results;
        this.workerCount = workerCount;
        this.workers = Executors.newFixedThreadPool(workerCount, namedThreads("evaluation-worker-"));
    }

    public void start() {
        for (int i = 0; i < workerCount; i++) {
            workers.execute(this::consumeUntilQueueClosed);
        }
    }

    /**
     * Waits for the workers to drain the queue. Call after the queue has been closed.
     *
     * @return {@code true} if every worker finished within the timeout
     */
    public boolean awaitCompletion(Duration timeout) throws InterruptedException {
        workers.shutdown(); // no new tasks; running workers carry on until the queue is drained
        return workers.awaitTermination(timeout.toMillis(), TimeUnit.MILLISECONDS);
    }

    public int failedEvaluations() {
        return failedEvaluations.get();
    }

    /** How many submissions each worker thread processed; shows the load being shared. */
    public Map<String, Integer> processedByWorker() {
        Map<String, Integer> snapshot = new ConcurrentHashMap<>();
        processedByWorker.forEach((worker, count) -> snapshot.put(worker, count.get()));
        return snapshot;
    }

    private void consumeUntilQueueClosed() {
        try {
            Optional<Submission> next = queue.take(); // blocks while the queue is empty
            while (next.isPresent()) {
                process(next.get());
                next = queue.take();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // restore the flag and let the worker exit
        }
    }

    private void process(Submission submission) {
        Optional<Exam> exam = exams.find(submission.examId());
        if (exam.isEmpty()) {
            recordFailure(submission, new IllegalStateException("Exam not found: " + submission.examId()));
            return;
        }
        // Evaluation runs on the evaluation executor; the worker waits for it (join) before
        // taking the next submission. That gives back-pressure: no worker races ahead and
        // piles up unfinished evaluations in memory.
        evaluator.evaluate(submission, exam.get())
                .thenAccept(results::record)
                .exceptionally(error -> {
                    recordFailure(submission, error);
                    return null;
                })
                .join();
        processedByWorker.computeIfAbsent(Thread.currentThread().getName(), name -> new AtomicInteger())
                .incrementAndGet();
    }

    private void recordFailure(Submission submission, Throwable error) {
        failedEvaluations.incrementAndGet();
        LOG.log(Level.WARNING, error, () -> "Evaluation failed for submission " + submission.submissionId());
    }

    private static ThreadFactory namedThreads(String prefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return runnable -> new Thread(runnable, prefix + counter.getAndIncrement());
    }
}
