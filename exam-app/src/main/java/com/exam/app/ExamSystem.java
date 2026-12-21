package com.exam.app;

import com.exam.examination.Exam;
import com.exam.examination.ExamCatalog;
import com.exam.result.AnswerEvaluator;
import com.exam.result.EvaluationWorkerPool;
import com.exam.result.ExamResult;
import com.exam.result.ResultCalculator;
import com.exam.result.ResultRepository;
import com.exam.student.Student;
import com.exam.student.StudentRegistry;
import com.exam.submission.DuplicateSubmissionGuard;
import com.exam.submission.SubmissionQueue;
import com.exam.submission.SubmissionReceipt;
import com.exam.submission.SubmissionService;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Wires the four modules together and is the single entry point used by the web frontend,
 * the demo and the system tests.
 *
 * <pre>
 *  students ──submit──▶ SubmissionService ──put──▶ SubmissionQueue ──take──▶ EvaluationWorkerPool
 *  (producers)          deadline + duplicate       (bounded buffer)          (consumers)
 *                       checks                                               │ CompletableFuture
 *                                                                            ▼
 *                                                            AnswerEvaluator ──▶ ResultRepository
 * </pre>
 */
public final class ExamSystem implements AutoCloseable {

    private static final int QUEUE_CAPACITY = 100;
    private static final int MAX_CONCURRENT_SCORING = 8;
    private static final Duration SHUTDOWN_TIMEOUT = Duration.ofSeconds(30);

    private final StudentRegistry students = new StudentRegistry();
    private final ExamCatalog exams = new ExamCatalog();
    private final ResultRepository results = new ResultRepository();
    private final SubmissionQueue queue = new SubmissionQueue(QUEUE_CAPACITY);
    private final SubmissionService submissions;
    private final ExecutorService evaluationExecutor;
    private final EvaluationWorkerPool workers;

    private ExamSystem(Clock clock, int workerThreads) {
        this.submissions = new SubmissionService(students, exams, new DuplicateSubmissionGuard(), queue, clock);
        // Questions are marked on their own pool, separate from the worker pool, so a worker
        // waiting for its evaluation can never starve the threads doing that evaluation.
        this.evaluationExecutor = Executors.newFixedThreadPool(MAX_CONCURRENT_SCORING);
        AnswerEvaluator evaluator = AnswerEvaluator.withDefaultScorers(
                new ResultCalculator(), evaluationExecutor, MAX_CONCURRENT_SCORING);
        this.workers = new EvaluationWorkerPool(queue, exams, evaluator, results, workerThreads);
    }

    /** Creates the system and starts its evaluation workers. */
    public static ExamSystem start(Clock clock, int workerThreads) {
        ExamSystem system = new ExamSystem(clock, workerThreads);
        system.workers.start();
        return system;
    }

    public void enrol(Student student) {
        students.enrol(student);
    }

    public void schedule(Exam exam) {
        exams.schedule(exam);
    }

    public Optional<Exam> findExam(String examId) {
        return exams.find(examId);
    }

    /** Submits answers; safe to call from many threads at once. */
    public SubmissionReceipt submit(String studentId, String examId, Map<String, String> answers)
            throws InterruptedException {
        return submissions.submit(studentId, examId, answers);
    }

    public Optional<ExamResult> resultOf(String studentId, String examId) {
        return results.find(studentId, examId);
    }

    public List<ExamResult> resultsFor(String examId) {
        return results.forExam(examId);
    }

    public Map<String, Integer> processedByWorker() {
        return workers.processedByWorker();
    }

    public int failedEvaluations() {
        return workers.failedEvaluations();
    }

    /**
     * Stops accepting submissions and waits until every queued submission has a result.
     */
    @Override
    public void close() throws InterruptedException {
        queue.close();
        workers.awaitCompletion(SHUTDOWN_TIMEOUT);
        evaluationExecutor.shutdown();
        evaluationExecutor.awaitTermination(SHUTDOWN_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
    }
}
