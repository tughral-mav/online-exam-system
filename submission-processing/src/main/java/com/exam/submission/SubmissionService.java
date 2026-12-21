package com.exam.submission;

import com.exam.examination.Exam;
import com.exam.examination.ExamCatalog;
import com.exam.examination.SubmissionWindow;
import com.exam.student.StudentDirectory;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The producer side of submission processing: validates a submission and, if it is
 * acceptable, places it on the {@link SubmissionQueue} for evaluation.
 *
 * <p>Checks run in this order: enrolled student, existing exam, submission window
 * (deadline), then the duplicate guard. Only a submission that passes every check
 * claims the student's slot, so a late or invalid attempt never blocks a later valid one.
 */
public class SubmissionService {

    private final StudentDirectory students;
    private final ExamCatalog exams;
    private final DuplicateSubmissionGuard duplicateGuard;
    private final SubmissionQueue queue;
    private final Clock clock;

    public SubmissionService(StudentDirectory students, ExamCatalog exams,
                             DuplicateSubmissionGuard duplicateGuard, SubmissionQueue queue, Clock clock) {
        this.students = students;
        this.exams = exams;
        this.duplicateGuard = duplicateGuard;
        this.queue = queue;
        this.clock = clock;
    }

    /**
     * Submits a student's answers. Safe to call from many threads at once.
     *
     * @throws InterruptedException if the thread is interrupted while waiting for queue space
     */
    public SubmissionReceipt submit(String studentId, String examId, Map<String, String> answers)
            throws InterruptedException {
        Instant now = clock.instant();
        Optional<SubmissionStatus> rejection = findRejectionReason(studentId, examId, now);
        if (rejection.isPresent()) {
            return SubmissionReceipt.rejected(rejection.get(), studentId, examId);
        }
        if (!duplicateGuard.tryClaim(studentId, examId)) {
            return SubmissionReceipt.rejected(SubmissionStatus.DUPLICATE, studentId, examId);
        }
        Submission submission = new Submission(UUID.randomUUID().toString(), studentId, examId, answers, now);
        enqueueOrReleaseClaim(submission);
        return SubmissionReceipt.accepted(submission);
    }

    private Optional<SubmissionStatus> findRejectionReason(String studentId, String examId, Instant now) {
        if (!students.isEnrolled(studentId)) {
            return Optional.of(SubmissionStatus.UNKNOWN_STUDENT);
        }
        Optional<Exam> exam = exams.find(examId);
        if (exam.isEmpty()) {
            return Optional.of(SubmissionStatus.UNKNOWN_EXAM);
        }
        SubmissionWindow window = exam.get().windowAt(now);
        if (window == SubmissionWindow.NOT_OPEN_YET) {
            return Optional.of(SubmissionStatus.NOT_OPEN_YET);
        }
        if (window == SubmissionWindow.CLOSED) {
            return Optional.of(SubmissionStatus.DEADLINE_PASSED);
        }
        return Optional.empty();
    }

    private void enqueueOrReleaseClaim(Submission submission) throws InterruptedException {
        boolean queued = false;
        try {
            queue.put(submission);
            queued = true;
        } finally {
            if (!queued) {
                duplicateGuard.release(submission.studentId(), submission.examId());
            }
        }
    }
}
