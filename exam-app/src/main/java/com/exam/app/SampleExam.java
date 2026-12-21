package com.exam.app;

import com.exam.examination.Exam;
import com.exam.examination.Question;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** The sample quiz used by the web frontend and the concurrency demo. */
public final class SampleExam {

    public static final String READ_WRITE_LOCK = "ReentrantReadWriteLock";
    public static final String WAITS_FOR_ITEM = "Waits until an item is available";
    public static final String THEN_COMBINE = "thenCombine()";
    public static final String SEMAPHORE_ANSWER = "limits the number of threads that can access a shared resource";

    private SampleExam() {
    }

    public static Exam create(String examId, Instant opensAt, Duration length) {
        return new Exam(examId, "SE423 Concurrency Quiz", List.of(
                Question.multipleChoice("Q1",
                        "Which class lets many threads read shared data at once but only one thread write?",
                        List.of("ReentrantLock", READ_WRITE_LOCK, "Semaphore", "Thread"), READ_WRITE_LOCK, 2),
                Question.multipleChoice("Q2",
                        "In producer-consumer, what does BlockingQueue.take() do when the queue is empty?",
                        List.of("Returns null", "Throws an exception", WAITS_FOR_ITEM, "Stops the program"),
                        WAITS_FOR_ITEM, 2),
                Question.multipleChoice("Q3",
                        "Which CompletableFuture method combines the results of two futures?",
                        List.of("thenApply()", THEN_COMBINE, "exceptionally()", "thenAccept()"), THEN_COMBINE, 2),
                Question.shortAnswer("Q4", "In one sentence, what does a semaphore do?", SEMAPHORE_ANSWER, 4)),
                opensAt, opensAt.plus(length));
    }
}
