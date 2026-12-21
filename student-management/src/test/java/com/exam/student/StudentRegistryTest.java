package com.exam.student;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class StudentRegistryTest {

    private final StudentRegistry registry = new StudentRegistry();

    @Test
    void enrolledStudentCanBeFound() {
        registry.enrol(new Student("2023532", "Ali"));

        assertTrue(registry.isEnrolled("2023532"));
        assertEquals("Ali", registry.find("2023532").orElseThrow().name());
    }

    @Test
    void unknownStudentIsNotEnrolled() {
        assertFalse(registry.isEnrolled("missing"));
    }

    @Test
    void enrollingSameIdTwiceIsRejected() {
        registry.enrol(new Student("S1", "Ali"));

        Student duplicate = new Student("S1", "Sara");
        assertThrows(IllegalArgumentException.class, () -> registry.enrol(duplicate));
    }

    @Test
    void blankIdIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Student(" ", "Ali"));
    }

    @Test
    void concurrentEnrolmentKeepsEveryStudent() throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        for (int i = 0; i < 500; i++) {
            String id = "S" + i;
            pool.execute(() -> registry.enrol(new Student(id, "Student " + id)));
        }
        pool.shutdown();
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));

        assertEquals(500, registry.all().size());
    }
}
