package com.exam.result;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe store of published results.
 *
 * <p>Evaluation threads write results while students and staff read them, so access is
 * guarded by a read-write lock. Recording is also a second line of defence against
 * duplicates: a student can only ever have one result per exam.
 */
public class ResultRepository {

    private record ResultKey(String studentId, String examId) {
    }

    private final Map<ResultKey, ExamResult> results = new HashMap<>();
    private final ReadWriteLock lock = new ReentrantReadWriteLock();

    /**
     * Stores a result unless the student already has one for that exam.
     *
     * @return {@code true} if stored, {@code false} if it was a duplicate and ignored
     */
    public boolean record(ExamResult result) {
        lock.writeLock().lock();
        try {
            return results.putIfAbsent(new ResultKey(result.studentId(), result.examId()), result) == null;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public Optional<ExamResult> find(String studentId, String examId) {
        lock.readLock().lock();
        try {
            return Optional.ofNullable(results.get(new ResultKey(studentId, examId)));
        } finally {
            lock.readLock().unlock();
        }
    }

    /** All results of an exam, ordered by student id. */
    public List<ExamResult> forExam(String examId) {
        lock.readLock().lock();
        try {
            return results.values().stream()
                    .filter(result -> result.examId().equals(examId))
                    .sorted(Comparator.comparing(ExamResult::studentId))
                    .toList();
        } finally {
            lock.readLock().unlock();
        }
    }
}
