package com.exam.examination;

import java.util.Objects;

/**
 * One exam question with its model answer and the marks it is worth.
 */
public record Question(String id, String text, QuestionType type, String modelAnswer, int marks) {

    public Question {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(modelAnswer, "modelAnswer");
        if (marks <= 0) {
            throw new IllegalArgumentException("Question marks must be positive: " + marks);
        }
    }

    public static Question multipleChoice(String id, String text, String correctOption, int marks) {
        return new Question(id, text, QuestionType.MULTIPLE_CHOICE, correctOption, marks);
    }

    public static Question shortAnswer(String id, String text, String modelAnswer, int marks) {
        return new Question(id, text, QuestionType.SHORT_ANSWER, modelAnswer, marks);
    }
}
