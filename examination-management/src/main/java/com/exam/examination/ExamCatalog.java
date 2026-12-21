package com.exam.examination;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe catalogue of scheduled exams. Read on every submission and evaluation,
 * written only when an exam is scheduled, so it is guarded by a read-write lock.
 */
public class ExamCatalog {

    private final Map<String, Exam> examsById = new HashMap<>();
    private final ReadWriteLock lock = new ReentrantReadWriteLock();

    /**
     * @throws IllegalArgumentException if an exam with the same id is already scheduled
     */
    public void schedule(Exam exam) {
        lock.writeLock().lock();
        try {
            if (examsById.containsKey(exam.id())) {
                throw new IllegalArgumentException("Exam already scheduled: " + exam.id());
            }
            examsById.put(exam.id(), exam);
        } finally {
            lock.writeLock().unlock();
        }
    }

    public Optional<Exam> find(String examId) {
        lock.readLock().lock();
        try {
            return Optional.ofNullable(examsById.get(examId));
        } finally {
            lock.readLock().unlock();
        }
    }
}
