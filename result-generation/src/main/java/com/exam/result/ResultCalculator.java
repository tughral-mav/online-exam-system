package com.exam.result;

/**
 * Turns marks into a percentage, grade and pass/fail outcome.
 *
 * <p>Developed test-first (red-green-refactor); see {@code docs/TDD.md}. It holds no state,
 * so a single instance can be shared by every evaluation thread.
 */
public class ResultCalculator {

    /** Students pass with grade D or better. */
    private static final double PASS_PERCENTAGE = Grade.D.minimumPercentage();

    public ExamResult calculate(String studentId, String examId, double obtainedMarks, int totalMarks) {
        validateMarks(obtainedMarks, totalMarks);
        double percentage = roundToTwoDecimals(obtainedMarks * 100.0 / totalMarks);
        return new ExamResult(studentId, examId, obtainedMarks, totalMarks,
                percentage, Grade.forPercentage(percentage), percentage >= PASS_PERCENTAGE);
    }

    private static void validateMarks(double obtainedMarks, int totalMarks) {
        if (totalMarks <= 0) {
            throw new IllegalArgumentException("Total marks must be positive: " + totalMarks);
        }
        if (obtainedMarks < 0) {
            throw new IllegalArgumentException("Obtained marks cannot be negative: " + obtainedMarks);
        }
        if (obtainedMarks > totalMarks) {
            throw new IllegalArgumentException(
                    "Obtained marks " + obtainedMarks + " exceed total marks " + totalMarks);
        }
    }

    private static double roundToTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
