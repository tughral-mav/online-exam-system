package com.exam.result;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

/**
 * Written FIRST (TDD red phase). Grading rules for an exam out of 100:
 * A >= 85, B >= 70, C >= 60, D >= 50 (pass mark), F below 50.
 * The boundary cases come from boundary-value analysis (Lab 10, section 3.2).
 */
class ResultCalculatorTest {

    private final ResultCalculator calculator = new ResultCalculator();

    @Test
    void fullMarksGiveHundredPercentAndGradeA() {
        ExamResult result = calculator.calculate("S1", "SE423", 20, 20);

        assertEquals(100.0, result.percentage());
        assertEquals(Grade.A, result.grade());
        assertTrue(result.passed());
    }

    @ParameterizedTest(name = "{0}/100 -> {1}")
    @CsvSource({
        "85, A", "84, B",
        "70, B", "69, C",
        "60, C", "59, D",
        "50, D", "49, F",
        "0,  F"
    })
    void gradeBoundaries(double obtained, Grade expected) {
        assertEquals(expected, calculator.calculate("S1", "SE423", obtained, 100).grade());
    }

    @Test
    void fiftyPercentIsTheLowestPass() {
        assertTrue(calculator.calculate("S1", "SE423", 50, 100).passed());
        assertFalse(calculator.calculate("S1", "SE423", 49.99, 100).passed());
    }

    @Test
    void percentageIsRoundedToTwoDecimalPlaces() {
        assertEquals(66.67, calculator.calculate("S1", "SE423", 2, 3).percentage());
    }

    @Test
    void partialMarksFromShortAnswersAreSupported() {
        ExamResult result = calculator.calculate("S1", "SE423", 7.5, 10);

        assertEquals(75.0, result.percentage());
        assertEquals(Grade.B, result.grade());
    }

    @Test
    void resultKeepsStudentExamAndMarks() {
        ExamResult result = calculator.calculate("S1", "SE423", 12, 20);

        assertEquals("S1", result.studentId());
        assertEquals("SE423", result.examId());
        assertEquals(12, result.obtainedMarks());
        assertEquals(20, result.totalMarks());
    }

    @Test
    void zeroTotalMarksIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate("S1", "SE423", 0, 0));
    }

    @Test
    void negativeObtainedMarksAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate("S1", "SE423", -1, 10));
    }

    @Test
    void obtainedMarksAboveTotalAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate("S1", "SE423", 11, 10));
    }
}
