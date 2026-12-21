package com.exam.examination;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Boundary-value analysis of the submission window (Lab 10, section 3.2). */
class ExamTest {

    private static final Instant OPENS = Instant.parse("2026-12-21T09:00:00Z");
    private static final Instant DEADLINE = Instant.parse("2026-12-21T10:00:00Z");

    private final Exam exam = new Exam("SE423", "Software Construction", List.of(
            Question.multipleChoice("Q1", "Which lock allows many readers?", List.of("A", "B", "C", "D"), "B", 2),
            Question.shortAnswer("Q2", "Define cohesion", "how related a module's responsibilities are", 3)),
            OPENS, DEADLINE);

    @Test
    void oneSecondBeforeOpeningIsNotOpenYet() {
        assertEquals(SubmissionWindow.NOT_OPEN_YET, exam.windowAt(OPENS.minusSeconds(1)));
    }

    @Test
    void openingMomentIsOpen() {
        assertEquals(SubmissionWindow.OPEN, exam.windowAt(OPENS));
    }

    @Test
    void exactDeadlineIsStillOpen() {
        assertEquals(SubmissionWindow.OPEN, exam.windowAt(DEADLINE));
    }

    @Test
    void oneMillisecondAfterDeadlineIsClosed() {
        assertEquals(SubmissionWindow.CLOSED, exam.windowAt(DEADLINE.plusMillis(1)));
    }

    @Test
    void totalMarksIsSumOfQuestionMarks() {
        assertEquals(5, exam.totalMarks());
    }

    @Test
    void deadlineBeforeOpeningIsRejected() {
        List<Question> questions = exam.questions();
        assertThrows(IllegalArgumentException.class,
                () -> new Exam("X", "Bad", questions, DEADLINE, OPENS));
    }

    @Test
    void examWithoutQuestionsIsRejected() {
        List<Question> none = List.of();
        assertThrows(IllegalArgumentException.class, () -> new Exam("X", "Empty", none, OPENS, DEADLINE));
    }

    @Test
    void catalogFindsScheduledExamAndRejectsDuplicates() {
        ExamCatalog catalog = new ExamCatalog();
        catalog.schedule(exam);

        assertTrue(catalog.find("SE423").isPresent());
        assertThrows(IllegalArgumentException.class, () -> catalog.schedule(exam));
    }

    @Test
    void correctOptionMustBeOneOfTheChoices() {
        List<String> options = List.of("A", "B");
        assertThrows(IllegalArgumentException.class,
                () -> Question.multipleChoice("Q9", "Pick", options, "Z", 1));
    }
}
