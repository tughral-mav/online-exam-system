package com.exam.examination;

/** How a question is answered, which decides how it is marked. */
public enum QuestionType {
    /** One correct option; marked by exact match. */
    MULTIPLE_CHOICE,
    /** Free text; marked by comparing it with the model answer. */
    SHORT_ANSWER
}
