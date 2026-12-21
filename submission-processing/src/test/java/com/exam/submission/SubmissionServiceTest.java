package com.exam.submission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.exam.examination.Exam;
import com.exam.examination.ExamCatalog;
import com.exam.examination.Question;
import com.exam.student.Student;
import com.exam.student.StudentRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SubmissionServiceTest {

    private static final Instant OPENS = Instant.parse("2026-12-21T09:00:00Z");
    private static final Instant DEADLINE = Instant.parse("2026-12-21T10:00:00Z");
    private static final Map<String, String> ANSWERS = Map.of("Q1", "B");

    private final StudentRegistry students = new StudentRegistry();
    private final ExamCatalog exams = new ExamCatalog();
    private final DuplicateSubmissionGuard guard = new DuplicateSubmissionGuard();
    private final SubmissionQueue queue = new SubmissionQueue(100);

    @BeforeEach
    void setUp() {
        students.enrol(new Student("S1", "Ali"));
        exams.schedule(new Exam("SE423", "Software Construction",
                List.of(Question.multipleChoice("Q1", "Pick B", List.of("A", "B", "C", "D"), "B", 1)), OPENS, DEADLINE));
    }

    private SubmissionService serviceAt(Instant now) {
        return new SubmissionService(students, exams, guard, queue, Clock.fixed(now, ZoneOffset.UTC));
    }

    @Test
    void validSubmissionIsAcceptedAndQueued() throws Exception {
        SubmissionReceipt receipt = serviceAt(OPENS.plusSeconds(60)).submit("S1", "SE423", ANSWERS);

        assertTrue(receipt.isAccepted());
        assertTrue(receipt.acceptedSubmissionId().isPresent());
        assertEquals(1, queue.pending());
        assertEquals("B", queue.take().orElseThrow().answerTo("Q1"));
    }

    @Test
    void secondSubmissionBySameStudentIsDuplicate() throws Exception {
        SubmissionService service = serviceAt(OPENS.plusSeconds(60));
        service.submit("S1", "SE423", ANSWERS);

        SubmissionReceipt second = service.submit("S1", "SE423", Map.of("Q1", "A"));

        assertEquals(SubmissionStatus.DUPLICATE, second.status());
        assertFalse(second.acceptedSubmissionId().isPresent());
        assertEquals(1, queue.pending());
    }

    @Test
    void submissionAfterDeadlineIsRejected() throws Exception {
        SubmissionReceipt receipt = serviceAt(DEADLINE.plusMillis(1)).submit("S1", "SE423", ANSWERS);

        assertEquals(SubmissionStatus.DEADLINE_PASSED, receipt.status());
        assertEquals(0, queue.pending());
    }

    @Test
    void submissionAtExactDeadlineIsAccepted() throws Exception {
        assertTrue(serviceAt(DEADLINE).submit("S1", "SE423", ANSWERS).isAccepted());
    }

    @Test
    void submissionBeforeExamOpensIsRejected() throws Exception {
        SubmissionReceipt receipt = serviceAt(OPENS.minusSeconds(1)).submit("S1", "SE423", ANSWERS);

        assertEquals(SubmissionStatus.NOT_OPEN_YET, receipt.status());
    }

    @Test
    void lateAttemptDoesNotUseUpTheStudentsSlot() throws Exception {
        serviceAt(OPENS.minusSeconds(1)).submit("S1", "SE423", ANSWERS);

        assertTrue(serviceAt(OPENS).submit("S1", "SE423", ANSWERS).isAccepted());
    }

    @Test
    void unknownStudentAndExamAreRejected() throws Exception {
        SubmissionService service = serviceAt(OPENS);

        assertEquals(SubmissionStatus.UNKNOWN_STUDENT, service.submit("nobody", "SE423", ANSWERS).status());
        assertEquals(SubmissionStatus.UNKNOWN_EXAM, service.submit("S1", "nothing", ANSWERS).status());
    }

    @Test
    void concurrentSubmissionsBySameStudentAcceptExactlyOne() throws Exception {
        SubmissionService service = serviceAt(OPENS.plusSeconds(60));
        int attempts = 50;
        CountDownLatch startTogether = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(16);

        Callable<SubmissionReceipt> attempt = () -> {
            startTogether.await();
            return service.submit("S1", "SE423", ANSWERS);
        };
        List<Future<SubmissionReceipt>> futures = IntStream.range(0, attempts)
                .mapToObj(i -> pool.submit(attempt))
                .toList();
        startTogether.countDown();

        long accepted = 0;
        for (Future<SubmissionReceipt> future : futures) {
            if (future.get(5, TimeUnit.SECONDS).isAccepted()) {
                accepted++;
            }
        }
        pool.shutdown();

        assertEquals(1, accepted);
        assertEquals(1, queue.pending());
    }

    @Test
    void claimIsReleasedWhenQueueIsClosed() throws Exception {
        queue.close();
        SubmissionService service = serviceAt(OPENS);

        boolean rejectedByClosedQueue = false;
        try {
            service.submit("S1", "SE423", ANSWERS);
        } catch (IllegalStateException expected) {
            rejectedByClosedQueue = true;
        }

        assertTrue(rejectedByClosedQueue);
        assertTrue(guard.tryClaim("S1", "SE423"), "slot must be free again after a failed enqueue");
    }
}
