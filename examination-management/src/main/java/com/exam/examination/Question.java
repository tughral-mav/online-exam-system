package com.exam.examination;

import java.util.List;
import java.util.Objects;

/**
 * One exam question with its model answer and the marks it is worth.
 *
 * @param options the choices shown to students; empty for short-answer questions
 */
public record Question(String id, String text, QuestionType type, List<String> options,
                       String modelAnswer, int marks) {

    public Question {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(modelAnswer, "modelAnswer");
        options = List.copyOf(options);
        if (marks <= 0) {
            throw new IllegalArgumentException("Question marks must be positive: " + marks);
        }
        if (type == QuestionType.MULTIPLE_CHOICE && !options.contains(modelAnswer)) {
            throw new IllegalArgumentException("Correct option must be one of the options: " + modelAnswer);
        }
    }

    public static Question multipleChoice(String id, String text, List<String> options,
                                          String correctOption, int marks) {
        return new Question(id, text, QuestionType.MULTIPLE_CHOICE, options, correctOption, marks);
    }

    public static Question shortAnswer(String id, String text, String modelAnswer, int marks) {
        return new Question(id, text, QuestionType.SHORT_ANSWER, List.of(), modelAnswer, marks);
    }
}
