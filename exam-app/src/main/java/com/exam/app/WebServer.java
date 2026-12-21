package com.exam.app;

import com.exam.examination.Exam;
import com.exam.examination.Question;
import com.exam.result.ExamResult;
import com.exam.submission.SubmissionReceipt;
import com.exam.submission.SubmissionStatus;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * Minimal web frontend built on the JDK's own HTTP server (no extra libraries).
 *
 * <p>Routes:
 * <ul>
 *   <li>{@code GET  /}            the single-page UI</li>
 *   <li>{@code GET  /api/exam}    the exam questions (without answers)</li>
 *   <li>{@code POST /api/submit}  submit answers (form fields: studentId, Q1, Q2 ...)</li>
 *   <li>{@code GET  /api/results} published results</li>
 *   <li>{@code POST /api/demo}    run the concurrency demo (form field: students)</li>
 * </ul>
 * Requests are handled on a thread pool, so several browsers can submit at the same time.
 */
public final class WebServer {

    private static final int REQUEST_THREADS = 16;
    private static final int MAX_DEMO_STUDENTS = 1000;

    private final ExamSystem system;
    private final String examId;
    private final HttpServer server;
    private final ExecutorService requestThreads = Executors.newFixedThreadPool(REQUEST_THREADS);

    public WebServer(ExamSystem system, String examId, int port) throws IOException {
        this.system = system;
        this.examId = examId;
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", this::handlePage);
        server.createContext("/api/exam", exchange -> respond(exchange, 200, examJson()));
        server.createContext("/api/submit", this::handleSubmit);
        server.createContext("/api/results", exchange -> respond(exchange, 200, resultsJson()));
        server.createContext("/api/demo", this::handleDemo);
        server.setExecutor(requestThreads);
    }

    public void start() {
        server.start();
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public void stop() {
        server.stop(0);
        requestThreads.shutdown();
    }

    private void handlePage(HttpExchange exchange) throws IOException {
        if (!"/".equals(exchange.getRequestURI().getPath())) {
            respond(exchange, 404, "{\"error\":\"Not found\"}");
            return;
        }
        try (InputStream page = WebServer.class.getResourceAsStream("/web/index.html")) {
            if (page == null) {
                throw new IllegalStateException("index.html is missing from the jar");
            }
            send(exchange, 200, "text/html; charset=utf-8", page.readAllBytes());
        }
    }

    private void handleSubmit(HttpExchange exchange) throws IOException {
        if (!requirePost(exchange)) {
            return;
        }
        Map<String, String> form = readForm(exchange);
        String studentId = form.getOrDefault("studentId", "").trim();
        form.remove("studentId");
        try {
            SubmissionReceipt receipt = system.submit(studentId, examId, form);
            respond(exchange, 200, "{\"status\":" + quote(receipt.status().name())
                    + ",\"accepted\":" + receipt.isAccepted()
                    + ",\"message\":" + quote(messageFor(receipt.status())) + "}");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            respond(exchange, 503, "{\"error\":\"Server is shutting down\"}");
        }
    }

    private void handleDemo(HttpExchange exchange) throws IOException {
        if (!requirePost(exchange)) {
            return;
        }
        int students = parseStudentCount(readForm(exchange).getOrDefault("students", "100"));
        try {
            respond(exchange, 200, demoJson(ConcurrencyDemo.run(students)));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            respond(exchange, 503, "{\"error\":\"Demo interrupted\"}");
        }
    }

    private static int parseStudentCount(String value) {
        try {
            return Math.max(1, Math.min(MAX_DEMO_STUDENTS, Integer.parseInt(value.trim())));
        } catch (NumberFormatException e) {
            return 100;
        }
    }

    static String messageFor(SubmissionStatus status) {
        return switch (status) {
            case ACCEPTED -> "Submission received. Your result will appear on the Results tab.";
            case DUPLICATE -> "You have already submitted this exam. Only your first submission counts.";
            case DEADLINE_PASSED -> "The deadline has passed. Submissions are closed.";
            case NOT_OPEN_YET -> "This exam is not open yet.";
            case UNKNOWN_STUDENT -> "Student ID not recognised. Check your registration number.";
            case UNKNOWN_EXAM -> "Exam not found.";
        };
    }

    // ---- JSON (built by hand to keep the project free of extra dependencies) ----

    private String examJson() {
        Exam exam = system.findExam(examId).orElseThrow();
        String questions = exam.questions().stream().map(WebServer::questionJson).collect(Collectors.joining(","));
        return "{\"id\":" + quote(exam.id()) + ",\"title\":" + quote(exam.title())
                + ",\"deadline\":" + quote(exam.deadline().toString())
                + ",\"totalMarks\":" + exam.totalMarks() + ",\"questions\":[" + questions + "]}";
    }

    private static String questionJson(Question question) {
        String options = question.options().stream().map(WebServer::quote).collect(Collectors.joining(","));
        return "{\"id\":" + quote(question.id()) + ",\"text\":" + quote(question.text())
                + ",\"type\":" + quote(question.type().name()) + ",\"marks\":" + question.marks()
                + ",\"options\":[" + options + "]}";
    }

    private String resultsJson() {
        List<ExamResult> results = system.resultsFor(examId);
        return results.stream().map(WebServer::resultJson).collect(Collectors.joining(",", "[", "]"));
    }

    private static String resultJson(ExamResult result) {
        return "{\"studentId\":" + quote(result.studentId()) + ",\"obtained\":" + result.obtainedMarks()
                + ",\"total\":" + result.totalMarks() + ",\"percentage\":" + result.percentage()
                + ",\"grade\":" + quote(result.grade().name()) + ",\"passed\":" + result.passed() + "}";
    }

    private static String demoJson(DemoReport report) {
        String workers = report.processedByWorker().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> "{\"worker\":" + quote(entry.getKey()) + ",\"processed\":" + entry.getValue() + "}")
                .collect(Collectors.joining(","));
        return "{\"students\":" + report.students()
                + ",\"accepted\":" + report.count(SubmissionStatus.ACCEPTED)
                + ",\"duplicates\":" + report.count(SubmissionStatus.DUPLICATE)
                + ",\"late\":" + report.count(SubmissionStatus.DEADLINE_PASSED)
                + ",\"results\":" + report.resultsGenerated()
                + ",\"accurate\":" + report.resultsMatchAcceptedSubmissions()
                + ",\"elapsedMillis\":" + report.elapsedMillis()
                + ",\"workers\":[" + workers + "]}";
    }

    static String quote(String text) {
        StringBuilder json = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            switch (c) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\n' -> json.append("\\n");
                case '\r' -> json.append("\\r");
                case '\t' -> json.append("\\t");
                default -> json.append(c < 0x20 ? String.format("\\u%04x", (int) c) : String.valueOf(c));
            }
        }
        return json.append('"').toString();
    }

    // ---- HTTP helpers ----

    private static boolean requirePost(HttpExchange exchange) throws IOException {
        if ("POST".equals(exchange.getRequestMethod())) {
            return true;
        }
        respond(exchange, 405, "{\"error\":\"Use POST\"}");
        return false;
    }

    private static Map<String, String> readForm(HttpExchange exchange) {
        try (InputStream body = exchange.getRequestBody()) {
            String encoded = new String(body.readAllBytes(), StandardCharsets.UTF_8);
            Map<String, String> fields = new HashMap<>();
            for (String pair : encoded.split("&")) {
                int equals = pair.indexOf('=');
                if (equals > 0) {
                    fields.put(decode(pair.substring(0, equals)), decode(pair.substring(equals + 1)));
                }
            }
            return fields;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static void respond(HttpExchange exchange, int status, String json) throws IOException {
        send(exchange, status, "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8));
    }

    private static void send(HttpExchange exchange, int status, String contentType, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }
}
