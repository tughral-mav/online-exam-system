package com.exam.result;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ResultRepositoryTest {

    private final ResultCalculator calculator = new ResultCalculator();
    private final ResultRepository repository = new ResultRepository();

    @Test
    void secondResultForSameStudentAndExamIsIgnored() {
        assertTrue(repository.record(calculator.calculate("S1", "SE423", 8, 10)));
        assertFalse(repository.record(calculator.calculate("S1", "SE423", 2, 10)));

        assertEquals(80.0, repository.find("S1", "SE423").orElseThrow().percentage());
    }

    @Test
    void concurrentRecordsKeepExactlyOneResult() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<Boolean>> attempts = IntStream.range(0, 40)
                .mapToObj(i -> pool.submit(() -> repository.record(calculator.calculate("S1", "SE423", i % 10, 10))))
                .toList();
        long stored = 0;
        for (Future<Boolean> attempt : attempts) {
            if (attempt.get()) {
                stored++;
            }
        }
        pool.shutdown();

        assertEquals(1, stored);
        assertEquals(1, repository.forExam("SE423").size());
    }
}
