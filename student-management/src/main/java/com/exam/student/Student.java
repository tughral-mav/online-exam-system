package com.exam.student;

import java.util.Objects;

/**
 * A student who may attempt examinations. Immutable, therefore safe to share between threads.
 */
public record Student(String id, String name) {

    public Student {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        if (id.isBlank()) {
            throw new IllegalArgumentException("Student id must not be blank");
        }
        if (name.isBlank()) {
            throw new IllegalArgumentException("Student name must not be blank");
        }
    }
}
