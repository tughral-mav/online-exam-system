package com.exam.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.exam.result.ExamResult;
import com.exam.result.Grade;
import com.exam.student.Student;
import com.exam.submission.SubmissionReceipt;
import com.exam.submission.SubmissionStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * System tests: each one drives the whole pipeline (submit -> queue -> workers ->
 * asynchronous evaluation -> results) through {@link ExamSystem}.
 */
class ExamSystemTest {

    private static final String EXAM = "SE423";
    private static final Instant OPENS = Instant.parse("2026-12-21T09:00:00Z");
    private static final Duration LENGTH = Duration.ofMinutes(60);
    private static final Map<String, String> ALL_CORRECT = Map.of(
            "Q1", SampleExam.READ_WRITE_LOCK,
            "Q2", SampleExam.WAITS_FOR_ITEM,
            "Q3", SampleExam.THEN_COMBINE,
            "Q4", SampleExam.SEMAPHORE_ANSWER);

    private AdjustableClock clock;
    private ExamSystem system;

    @BeforeEach
    void startSystem() {
        clock = new AdjustableClock(OPENS.plusSeconds(60));
        system = ExamSystem.start(clock, 4);
        system.schedule(SampleExam.create(EXAM, OPENS, LENGTH));
        for (int i = 1; i <= 300; i++) {
            system.enrol(new Student(ConcurrencyDemo.studentId(i), "Student " + i));
        }
    }

    @AfterEach
    void stopSystem() throws InterruptedException {
        system.close();
    }

    /** Closing waits until every queued submission has been evaluated. */
    private void finishProcessing() throws InterruptedException {
        system.close();
    }

    // ---- valid submissions ----

    @Test
    void validSubmissionIsAcceptedAndProducesAResult() throws Exception {
        SubmissionReceipt receipt = system.submit("S001", EXAM, ALL_CORRECT);
        finishProcessing();

        assertTrue(receipt.isAccepted());
        assertTrue(system.resultOf("S001", EXAM).isPresent());
    }

    @Test
    void unknownStudentIsRejectedAndGetsNoResult() throws Exception {
        SubmissionReceipt receipt = system.submit("NOT-ENROLLED", EXAM, ALL_CORRECT);
        finishProcessing();

        assertEquals(SubmissionStatus.UNKNOWN_STUDENT, receipt.status());
        assertTrue(system.resultsFor(EXAM).isEmpty());
    }

    // ---- duplicate submissions ----

    @Test
    void resubmissionIsRejectedAndFirstAnswersCount() throws Exception {
        system.submit("S001", EXAM, ALL_CORRECT);
        SubmissionReceipt second = system.submit("S001", EXAM, Map.of());
        finishProcessing();

        assertEquals(SubmissionStatus.DUPLICATE, second.status());
        assertEquals(100.0, system.resultOf("S001", EXAM).orElseThrow().percentage());
    }

    @Test
    void simultaneousDuplicateSubmissionsProduceExactlyOneResult() throws Exception {
        List<SubmissionReceipt> receipts = submitConcurrently(30, i -> "S001");
        finishProcessing();

        assertEquals(1, receipts.stream().filter(SubmissionReceipt::isAccepted).count());
        assertEquals(29, receipts.stream().filter(r -> r.status() == SubmissionStatus.DUPLICATE).count());
        assertEquals(1, system.resultsFor(EXAM).size());
    }

    // ---- examination deadlines ----

    @Test
    void submissionAfterDeadlineIsRejectedAndGetsNoResult() throws Exception {
        clock.advance(LENGTH); // now one minute past the deadline
        SubmissionReceipt receipt = system.submit("S001", EXAM, ALL_CORRECT);
        finishProcessing();

        assertEquals(SubmissionStatus.DEADLINE_PASSED, receipt.status());
        assertFalse(system.resultOf("S001", EXAM).isPresent());
    }

    @Test
    void submissionExactlyAtDeadlineIsAccepted() throws Exception {
        clock.advance(LENGTH.minusSeconds(60)); // exactly the deadline
        assertTrue(system.submit("S001", EXAM, ALL_CORRECT).isAccepted());
    }

    @Test
    void submissionBeforeExamOpensIsRejected() throws Exception {
        ExamSystem early = ExamSystem.start(new AdjustableClock(OPENS.minusSeconds(1)), 1);
        early.schedule(SampleExam.create(EXAM, OPENS, LENGTH));
        early.enrol(new Student("S001", "Ali"));

        SubmissionReceipt receipt = early.submit("S001", EXAM, ALL_CORRECT);
        early.close();

        assertEquals(SubmissionStatus.NOT_OPEN_YET, receipt.status());
    }

    // ---- result calculation ----

    @Test
    void allCorrectAnswersScoreFullMarks() throws Exception {
        system.submit("S001", EXAM, ALL_CORRECT);
        finishProcessing();

        ExamResult result = system.resultOf("S001", EXAM).orElseThrow();
        assertEquals(10.0, result.obtainedMarks());
        assertEquals(100.0, result.percentage());
        assertEquals(Grade.A, result.grade());
        assertTrue(result.passed());
    }

    @Test
    void mixedAnswersAreMarkedAccurately() throws Exception {
        // Q1 correct (2), Q2 wrong (0), Q3 correct (2), Q4 blank (0) -> 4 / 10
        system.submit("S001", EXAM, Map.of("Q1", SampleExam.READ_WRITE_LOCK, "Q2", "Returns null",
                "Q3", SampleExam.THEN_COMBINE));
        finishProcessing();

        ExamResult result = system.resultOf("S001", EXAM).orElseThrow();
        assertEquals(4.0, result.obtainedMarks());
        assertEquals(40.0, result.percentage());
        assertEquals(Grade.F, result.grade());
        assertFalse(result.passed());
    }

    @Test
    void shortAnswerEarnsPartialMarks() throws Exception {
        // model answer key terms: limits, number, threads, can, access, shared, resource (7)
        // this answer contains: threads, access, shared, resource (4) -> 4/7 of 4 marks = 2.29
        system.submit("S001", EXAM, Map.of("Q4", "it lets threads access a shared resource"));
        finishProcessing();

        assertEquals(2.29, system.resultOf("S001", EXAM).orElseThrow().obtainedMarks());
    }

    @Test
    void manyStudentsSubmittingSimultaneouslyAllGetAccurateResults() throws Exception {
        int students = 300;
        List<SubmissionReceipt> receipts = submitConcurrently(students, ConcurrencyDemo::studentId);
        finishProcessing();

        assertEquals(students, receipts.stream().filter(SubmissionReceipt::isAccepted).count());
        assertEquals(students, system.resultsFor(EXAM).size());
        assertEquals(0, system.failedEvaluations());
        system.resultsFor(EXAM).forEach(result -> assertEquals(100.0, result.percentage()));
    }

    /** Releases {@code count} submissions at the same instant from a thread pool. */
    private List<SubmissionReceipt> submitConcurrently(int count, java.util.function.IntFunction<String> studentFor)
            throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(32);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<SubmissionReceipt>> futures = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            String studentId = studentFor.apply(i);
            Callable<SubmissionReceipt> attempt = () -> {
                go.await();
                return system.submit(studentId, EXAM, ALL_CORRECT);
            };
            futures.add(pool.submit(attempt));
        }
        go.countDown();
        List<SubmissionReceipt> receipts = new ArrayList<>();
        for (Future<SubmissionReceipt> future : futures) {
            receipts.add(future.get(10, TimeUnit.SECONDS));
        }
        pool.shutdown();
        return receipts;
    }
}
