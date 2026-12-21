package com.exam.student;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe store of enrolled students.
 *
 * <p>Students are looked up on every submission but enrolled rarely, so a read-write lock
 * lets many submission threads read at the same time while enrolment gets exclusive access.
 */
public class StudentRegistry implements StudentDirectory {

    private final Map<String, Student> studentsById = new HashMap<>();
    private final ReadWriteLock lock = new ReentrantReadWriteLock();

    /**
     * Enrols a student.
     *
     * @throws IllegalArgumentException if a student with the same id is already enrolled
     */
    public void enrol(Student student) {
        lock.writeLock().lock();
        try {
            if (studentsById.containsKey(student.id())) {
                throw new IllegalArgumentException("Student already enrolled: " + student.id());
            }
            studentsById.put(student.id(), student);
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public boolean isEnrolled(String studentId) {
        return find(studentId).isPresent();
    }

    @Override
    public Optional<Student> find(String studentId) {
        lock.readLock().lock();
        try {
            return Optional.ofNullable(studentsById.get(studentId));
        } finally {
            lock.readLock().unlock();
        }
    }

    public List<Student> all() {
        lock.readLock().lock();
        try {
            return List.copyOf(studentsById.values());
        } finally {
            lock.readLock().unlock();
        }
    }
}
