package com.exam.result;

/** Turns marks into a percentage, grade and pass/fail outcome. */
public class ResultCalculator {

    public ExamResult calculate(String studentId, String examId, double obtainedMarks, int totalMarks) {
        if (totalMarks <= 0 || obtainedMarks < 0 || obtainedMarks > totalMarks) {
            throw new IllegalArgumentException("Invalid marks");
        }
        double percentage = Math.round(obtainedMarks * 100.0 / totalMarks * 100.0) / 100.0;
        Grade grade;
        if (percentage >= 85) {
            grade = Grade.A;
        } else if (percentage >= 70) {
            grade = Grade.B;
        } else if (percentage >= 60) {
            grade = Grade.C;
        } else if (percentage >= 50) {
            grade = Grade.D;
        } else {
            grade = Grade.F;
        }
        return new ExamResult(studentId, examId, obtainedMarks, totalMarks, percentage, grade, percentage >= 50);
    }
}
