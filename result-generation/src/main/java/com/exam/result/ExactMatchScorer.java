package com.exam.result;

import com.exam.examination.Question;

/** Marks multiple-choice answers: full marks for the correct option, otherwise none. */
public class ExactMatchScorer implements AnswerScorer {

    @Override
    public double score(Question question, String answer) {
        return question.modelAnswer().trim().equalsIgnoreCase(answer.trim()) ? 1.0 : 0.0;
    }
}
