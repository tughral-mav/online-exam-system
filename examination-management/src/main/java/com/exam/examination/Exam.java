package com.exam.examination;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * An examination session: its questions and the window in which submissions are accepted.
 * Immutable, so many submission threads can read it without locking.
 */
public record Exam(String id, String title, List<Question> questions, Instant opensAt, Instant deadline) {

    public Exam {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(opensAt, "opensAt");
        Objects.requireNonNull(deadline, "deadline");
        questions = List.copyOf(questions);
        if (questions.isEmpty()) {
            throw new IllegalArgumentException("An exam needs at least one question");
        }
        if (!deadline.isAfter(opensAt)) {
            throw new IllegalArgumentException("Deadline must be after the opening time");
        }
    }

    /** Where {@code moment} falls relative to the submission window; both ends are inclusive. */
    public SubmissionWindow windowAt(Instant moment) {
        if (moment.isBefore(opensAt)) {
            return SubmissionWindow.NOT_OPEN_YET;
        }
        if (moment.isAfter(deadline)) {
            return SubmissionWindow.CLOSED;
        }
        return SubmissionWindow.OPEN;
    }

    public int totalMarks() {
        return questions.stream().mapToInt(Question::marks).sum();
    }
}
