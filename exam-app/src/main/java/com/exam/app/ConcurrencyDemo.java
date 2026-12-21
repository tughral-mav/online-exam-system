package com.exam.app;

import com.exam.student.Student;
import com.exam.submission.SubmissionReceipt;
import com.exam.submission.SubmissionStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Demonstrates concurrent submission processing.
 *
 * <ol>
 *   <li>Every student submits at the same instant (a {@link CountDownLatch} releases all
 *       threads together). Every 5th student also submits a second time, concurrently,
 *       to show duplicate prevention.</li>
 *   <li>The clock then jumps past the deadline and a few latecomers try to submit.</li>
 *   <li>The system is closed, which waits until every accepted submission has a result.</li>
 * </ol>
 */
public final class ConcurrencyDemo {

    private static final String EXAM_ID = "DEMO";
    private static final int STUDENT_THREADS = 32;
    private static final int WORKER_THREADS = 4;
    private static final int LATECOMERS = 5;
    private static final int DUPLICATE_EVERY = 5;

    private ConcurrencyDemo() {
    }

    public static DemoReport run(int studentCount) throws InterruptedException {
        AdjustableClock clock = new AdjustableClock(Instant.now());
        ExamSystem system = ExamSystem.start(clock, WORKER_THREADS);
        system.schedule(SampleExam.create(EXAM_ID, clock.instant(), Duration.ofMinutes(60)));
        for (int i = 1; i <= studentCount + LATECOMERS; i++) {
            system.enrol(new Student(studentId(i), "Student " + i));
        }

        long startNanos = System.nanoTime();
        List<SubmissionReceipt> receipts;
        try {
            receipts = new ArrayList<>(submitAllAtOnce(system, studentCount));
            clock.advance(Duration.ofMinutes(61)); // the deadline has now passed
            for (int i = studentCount + 1; i <= studentCount + LATECOMERS; i++) {
                receipts.add(system.submit(studentId(i), EXAM_ID, SimulatedAnswers.forStudent(i)));
            }
        } finally {
            system.close(); // waits for every accepted submission to be evaluated
        }
        long elapsedMillis = (System.nanoTime() - startNanos) / 1_000_000;

        return new DemoReport(studentCount, countByStatus(receipts),
                system.resultsFor(EXAM_ID).size(), system.processedByWorker(), elapsedMillis);
    }

    /** Submits for every student from a thread pool, all released at the same moment. */
    private static List<SubmissionReceipt> submitAllAtOnce(ExamSystem system, int studentCount)
            throws InterruptedException {
        ExecutorService studentThreads = Executors.newFixedThreadPool(STUDENT_THREADS);
        CountDownLatch startSignal = new CountDownLatch(1);
        List<Future<SubmissionReceipt>> pending = new ArrayList<>();
        for (int i = 1; i <= studentCount; i++) {
            int student = i;
            Callable<SubmissionReceipt> attempt = () -> {
                startSignal.await(); // every thread waits here until the signal
                return system.submit(studentId(student), EXAM_ID, SimulatedAnswers.forStudent(student));
            };
            pending.add(studentThreads.submit(attempt));
            if (student % DUPLICATE_EVERY == 0) {
                pending.add(studentThreads.submit(attempt)); // same student, second attempt
            }
        }
        startSignal.countDown(); // go!
        try {
            List<SubmissionReceipt> receipts = new ArrayList<>();
            for (Future<SubmissionReceipt> future : pending) {
                receipts.add(future.get());
            }
            return receipts;
        } catch (ExecutionException e) {
            throw new IllegalStateException("A simulated student failed to submit", e.getCause());
        } finally {
            studentThreads.shutdown();
        }
    }

    private static Map<SubmissionStatus, Integer> countByStatus(List<SubmissionReceipt> receipts) {
        Map<SubmissionStatus, Integer> counts = new EnumMap<>(SubmissionStatus.class);
        receipts.forEach(receipt -> counts.merge(receipt.status(), 1, Integer::sum));
        return counts;
    }

    static String studentId(int number) {
        return String.format("S%03d", number);
    }
}
