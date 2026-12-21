package com.exam.submission;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Makes sure each student is accepted at most once per exam, even when the same student
 * submits from several threads at the same moment.
 *
 * <p>Checking "already submitted?" and recording the submission must happen as one atomic
 * step; otherwise two threads could both see "not yet" and both be accepted. A
 * {@link ReentrantLock} turns the check-then-act into a single critical section.
 */
public class DuplicateSubmissionGuard {

    private record AttemptKey(String studentId, String examId) {
    }

    private final Set<AttemptKey> claimed = new HashSet<>();
    private final Lock lock = new ReentrantLock();

    /**
     * Claims the student's single submission slot for an exam.
     *
     * @return {@code true} for the first caller, {@code false} for every later or concurrent caller
     */
    public boolean tryClaim(String studentId, String examId) {
        lock.lock();
        try {
            return claimed.add(new AttemptKey(studentId, examId));
        } finally {
            lock.unlock();
        }
    }

    /** Gives the slot back, used when an accepted submission could not be queued. */
    public void release(String studentId, String examId) {
        lock.lock();
        try {
            claimed.remove(new AttemptKey(studentId, examId));
        } finally {
            lock.unlock();
        }
    }
}
