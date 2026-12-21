package com.exam.student;

import java.util.Optional;

/**
 * Read-only view of enrolled students. Other modules depend on this narrow interface
 * rather than on the registry implementation (low coupling).
 */
public interface StudentDirectory {

    boolean isEnrolled(String studentId);

    Optional<Student> find(String studentId);
}
