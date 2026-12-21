package com.exam.submission;

/** Outcome of an attempt to submit an exam. */
public enum SubmissionStatus {
    ACCEPTED,
    UNKNOWN_STUDENT,
    UNKNOWN_EXAM,
    NOT_OPEN_YET,
    DEADLINE_PASSED,
    DUPLICATE
}
