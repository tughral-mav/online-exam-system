package com.exam.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.exam.student.Student;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Smoke test of the frontend's HTTP API on a random free port. */
class WebServerTest {

    private final HttpClient http = HttpClient.newHttpClient();
    private ExamSystem system;
    private WebServer server;

    @BeforeEach
    void start() throws Exception {
        Instant now = Instant.now();
        system = ExamSystem.start(new AdjustableClock(now), 2);
        system.schedule(SampleExam.create("WEB", now, Duration.ofMinutes(60)));
        system.enrol(new Student("2023532", "Tester"));
        server = new WebServer(system, "WEB", 0);
        server.start();
    }

    @AfterEach
    void stop() throws InterruptedException {
        server.stop();
        system.close();
    }

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(path)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String form) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + server.port() + path);
    }

    @Test
    void servesPageAndExamWithoutAnswers() throws Exception {
        assertTrue(get("/").body().contains("Online Examination System"));

        String exam = get("/api/exam").body();
        assertTrue(exam.contains("\"Q1\""));
        assertTrue(!exam.contains(SampleExam.SEMAPHORE_ANSWER), "model answers must not be sent to students");
    }

    @Test
    void submitThenDuplicateShowsClearMessages() throws Exception {
        String form = "studentId=2023532&Q1=ReentrantReadWriteLock";

        assertTrue(post("/api/submit", form).body().contains("\"status\":\"ACCEPTED\""));
        assertTrue(post("/api/submit", form).body().contains("\"status\":\"DUPLICATE\""));
    }

    @Test
    void submitRequiresPost() throws Exception {
        assertEquals(405, get("/api/submit").statusCode());
    }

    @Test
    void unknownPathIsNotFound() throws Exception {
        assertEquals(404, get("/nothing").statusCode());
    }

    @Test
    void jsonStringsAreEscaped() {
        assertEquals("\"a\\\"b\\\\c\\n\"", WebServer.quote("a\"b\\c\n"));
    }
}
