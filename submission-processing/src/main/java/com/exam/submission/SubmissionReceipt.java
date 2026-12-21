package com.exam.submission;

import java.util.Optional;

/**
 * What the student is told after submitting: whether it was accepted and, if so, its id.
 */
public record SubmissionReceipt(SubmissionStatus status, String studentId, String examId, String submissionId) {

    static SubmissionReceipt accepted(Submission submission) {
        return new SubmissionReceipt(SubmissionStatus.ACCEPTED,
                submission.studentId(), submission.examId(), submission.submissionId());
    }

    static SubmissionReceipt rejected(SubmissionStatus reason, String studentId, String examId) {
        return new SubmissionReceipt(reason, studentId, examId, null);
    }

    public boolean isAccepted() {
        return status == SubmissionStatus.ACCEPTED;
    }

    public Optional<String> acceptedSubmissionId() {
        return Optional.ofNullable(submissionId);
    }
}
