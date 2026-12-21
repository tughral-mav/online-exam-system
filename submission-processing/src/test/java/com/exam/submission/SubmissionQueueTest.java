package com.exam.submission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SubmissionQueueTest {

    private static Submission submission(String studentId) {
        return new Submission("id-" + studentId, studentId, "SE423", Map.of(), Instant.EPOCH);
    }

    @Test
    void consumersReceiveBacklogBeforeEndOfStream() throws Exception {
        SubmissionQueue queue = new SubmissionQueue(10);
        queue.put(submission("S1"));
        queue.put(submission("S2"));
        queue.close();

        assertEquals("S1", queue.take().orElseThrow().studentId());
        assertEquals("S2", queue.take().orElseThrow().studentId());
        assertTrue(queue.take().isEmpty());
        assertTrue(queue.take().isEmpty(), "every consumer must see end of stream");
    }

    @Test
    void putAfterCloseIsRejected() throws Exception {
        SubmissionQueue queue = new SubmissionQueue(10);
        queue.close();

        Submission late = submission("S1");
        assertThrows(IllegalStateException.class, () -> queue.put(late));
    }

    @Test
    void capacityMustBePositive() {
        assertThrows(IllegalArgumentException.class, () -> new SubmissionQueue(0));
    }
}
