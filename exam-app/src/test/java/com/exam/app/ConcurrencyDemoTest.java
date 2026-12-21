package com.exam.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.exam.submission.SubmissionStatus;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ConcurrencyDemoTest {

    @Test
    void demoAcceptsEachStudentOnceAndBlocksDuplicatesAndLatecomers() throws Exception {
        DemoReport report = ConcurrencyDemo.run(100);

        assertEquals(100, report.count(SubmissionStatus.ACCEPTED));
        assertEquals(20, report.count(SubmissionStatus.DUPLICATE)); // every 5th student tried twice
        assertEquals(5, report.count(SubmissionStatus.DEADLINE_PASSED));
        assertEquals(100, report.resultsGenerated());
        assertTrue(report.resultsMatchAcceptedSubmissions());
        assertEquals(100, report.processedByWorker().values().stream().mapToInt(Integer::intValue).sum());
    }

    @Test
    void consoleReportShowsTheOutcome() throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        ExamApplication.printDemo(ConcurrencyDemo.run(10), new PrintStream(buffer, true, StandardCharsets.UTF_8));

        String output = buffer.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("One result per accepted submission     : YES"), output);
    }
}
