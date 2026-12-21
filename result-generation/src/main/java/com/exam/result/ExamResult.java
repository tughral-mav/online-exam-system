package com.exam.result;

/** The final result of one student in one exam. */
public record ExamResult(String studentId, String examId, double obtainedMarks, int totalMarks,
                         double percentage, Grade grade, boolean passed) {
}
