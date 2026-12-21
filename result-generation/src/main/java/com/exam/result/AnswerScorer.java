package com.exam.result;

import com.exam.examination.Question;

/**
 * Marks one answer. Implementations return the fraction of the question's marks earned,
 * from 0.0 (wrong or blank) to 1.0 (fully correct).
 *
 * <p>This is the extension point for AI marking: a scorer backed by a language model can be
 * plugged in without changing the evaluator, the workers or any other module.
 */
@FunctionalInterface
public interface AnswerScorer {

    double score(Question question, String answer);
}
