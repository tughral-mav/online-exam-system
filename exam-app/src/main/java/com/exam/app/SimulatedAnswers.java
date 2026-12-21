package com.exam.app;

import java.util.Map;

/** Varied but repeatable answers for simulated students, so the demo produces a spread of grades. */
final class SimulatedAnswers {

    private SimulatedAnswers() {
    }

    static Map<String, String> forStudent(int number) {
        return Map.of(
                "Q1", number % 2 == 0 ? SampleExam.READ_WRITE_LOCK : "Semaphore",
                "Q2", number % 3 == 0 ? "Returns null" : SampleExam.WAITS_FOR_ITEM,
                "Q3", number % 4 == 0 ? "thenApply()" : SampleExam.THEN_COMBINE,
                "Q4", number % 5 == 0 ? "it controls threads" : SampleExam.SEMAPHORE_ANSWER);
    }
}
