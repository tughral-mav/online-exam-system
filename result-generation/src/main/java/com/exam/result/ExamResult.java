package com.exam.result;

/**
 * The final result of one student in one exam. Immutable, so it can be published from an
 * evaluation thread and read by any other thread safely.
 */
public record ExamResult(String studentId, String examId, double obtainedMarks, int totalMarks,
                         double percentage, Grade grade, boolean passed) {
}
