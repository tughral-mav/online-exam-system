package com.exam.submission;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

/**
 * A student's answers to one exam, accepted for evaluation. Immutable so it can be handed
 * from the producer thread to a consumer thread without further synchronisation.
 *
 * @param answers answer text keyed by question id; unanswered questions are simply absent
 */
public record Submission(String submissionId, String studentId, String examId,
                         Map<String, String> answers, Instant submittedAt) {

    public Submission {
        Objects.requireNonNull(submissionId, "submissionId");
        Objects.requireNonNull(studentId, "studentId");
        Objects.requireNonNull(examId, "examId");
        Objects.requireNonNull(submittedAt, "submittedAt");
        answers = Map.copyOf(answers);
    }

    /** The answer given for a question, or an empty string when it was left blank. */
    public String answerTo(String questionId) {
        return answers.getOrDefault(questionId, "");
    }
}
