package com.exam.app;

import com.exam.student.Student;
import com.exam.submission.SubmissionStatus;
import java.io.IOException;
import java.io.PrintStream;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;

/**
 * Starts the online examination system.
 *
 * <ul>
 *   <li>{@code java -jar exam-app.jar}         web frontend on http://localhost:8080</li>
 *   <li>{@code java -jar exam-app.jar --demo}  console demonstration of concurrent submissions</li>
 * </ul>
 */
public final class ExamApplication {

    static final String EXAM_ID = "SE423-QUIZ";
    private static final int PORT = 8080;
    private static final int WORKER_THREADS = 4;
    private static final int ENROLLED_STUDENTS = 50;
    private static final int DEMO_STUDENTS = 200;
    private static final Duration EXAM_LENGTH = Duration.ofMinutes(60);

    private ExamApplication() {
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        PrintStream console = System.out;
        if (Arrays.asList(args).contains("--demo")) {
            printDemo(ConcurrencyDemo.run(DEMO_STUDENTS), console);
        } else {
            startWebServer(console);
        }
    }

    private static void startWebServer(PrintStream console) throws IOException {
        Clock clock = Clock.systemUTC();
        ExamSystem system = ExamSystem.start(clock, WORKER_THREADS);
        system.schedule(SampleExam.create(EXAM_ID, clock.instant(), EXAM_LENGTH));
        system.enrol(new Student("2023532", "Registered Student"));
        for (int i = 1; i <= ENROLLED_STUDENTS; i++) {
            system.enrol(new Student(ConcurrencyDemo.studentId(i), "Student " + i));
        }

        WebServer server = new WebServer(system, EXAM_ID, PORT);
        server.start();
        console.printf("Online Examination System running at http://localhost:%d%n", server.port());
        console.printf("Exam %s is open for %d minutes. Student IDs: 2023532, S001 to S%03d.%n",
                EXAM_ID, EXAM_LENGTH.toMinutes(), ENROLLED_STUDENTS);
        console.println("Press Ctrl+C to stop.");
    }

    static void printDemo(DemoReport report, PrintStream console) {
        console.println("=== Concurrent submission demo ===");
        console.printf("Students submitting at the same moment : %d%n", report.students());
        console.printf("Accepted                               : %d%n", report.count(SubmissionStatus.ACCEPTED));
        console.printf("Rejected as duplicate                  : %d%n", report.count(SubmissionStatus.DUPLICATE));
        console.printf("Rejected after deadline                : %d%n",
                report.count(SubmissionStatus.DEADLINE_PASSED));
        console.printf("Results generated                      : %d%n", report.resultsGenerated());
        console.printf("One result per accepted submission     : %s%n",
                report.resultsMatchAcceptedSubmissions() ? "YES" : "NO");
        console.printf("Total time                             : %d ms%n", report.elapsedMillis());
        console.println("Submissions processed by each worker thread:");
        report.processedByWorker().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> console.printf("  %-22s %d%n", entry.getKey(), entry.getValue()));
    }
}
