package com.exam.submission;

import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The buffer between producers (students submitting) and consumers (evaluation workers).
 *
 * <p>It is bounded: when evaluation falls behind, {@link #put} blocks the producer instead of
 * letting memory grow without limit. {@link #close()} adds an end-of-stream marker after all
 * queued submissions, so consumers finish the backlog before they stop.
 */
public class SubmissionQueue {

    private static final Optional<Submission> END_OF_STREAM = Optional.empty();

    private final BlockingQueue<Optional<Submission>> buffer;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    public SubmissionQueue(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Queue capacity must be positive: " + capacity);
        }
        this.buffer = new LinkedBlockingQueue<>(capacity);
    }

    /**
     * Adds a submission, waiting while the queue is full.
     *
     * @throws IllegalStateException if the queue has been closed
     */
    public void put(Submission submission) throws InterruptedException {
        if (closed.get()) {
            throw new IllegalStateException("Submission queue is closed");
        }
        buffer.put(Optional.of(submission));
    }

    /**
     * Takes the next submission, waiting while the queue is empty.
     *
     * @return the submission, or empty once the queue is closed and drained
     */
    public Optional<Submission> take() throws InterruptedException {
        Optional<Submission> next = buffer.take();
        if (next.isEmpty()) {
            buffer.put(END_OF_STREAM); // leave the marker for the other consumers
        }
        return next;
    }

    /** Stops accepting submissions; consumers stop after the remaining ones are taken. */
    public void close() throws InterruptedException {
        if (closed.compareAndSet(false, true)) {
            buffer.put(END_OF_STREAM);
        }
    }

    public int pending() {
        return (int) buffer.stream().filter(Optional::isPresent).count();
    }
}
