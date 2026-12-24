package com.codearena.cli.command;

import static org.assertj.core.api.Assertions.assertThat;

import com.codearena.cli.CodeArenaCliApplication;
import com.codearena.cli.client.CodeArenaApiClient;
import com.codearena.cli.session.SessionStore;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

class CatalogSubmissionCoachCommandsTest {

    @TempDir Path tempDir;

    @Test
    void executesCatalogSubmissionCoachAndRecommendationCommands() throws IOException {
        HttpServer server = startServer();
        try {
            StringWriter out = new StringWriter();
            StringWriter err = new StringWriter();
            runWorkflowCommands(server, out, err);
            assertThat(out.toString())
                    .contains("arrays")
                    .contains("Limits: 2000 ms")
                    .contains("Sample / Public Test Cases")
                    .contains("[COMPILATION_ERROR]")
                    .contains("syntax error")
                    .contains("[NOT ANALYZED]")
                    .contains("[FALLBACK] Coach")
                    .contains("[FALLBACK] Code Review")
                    .contains("Study Recommendations");
        } finally {
            server.stop(0);
        }
    }

    private void runWorkflowCommands(HttpServer server, StringWriter out, StringWriter err) {
        assertThat(cli(server, out, err).execute("topics")).isZero();
        assertThat(cli(server, out, err).execute("problem", "1")).isZero();
        assertThat(cli(server, out, err).execute("submissions")).isZero();
        assertThat(cli(server, out, err).execute("submission", "9")).isZero();
        assertThat(cli(server, out, err).execute("quality", "9")).isZero();
        assertThat(cli(server, out, err).execute("hint", "1", "--current", "1")).isZero();
        assertThat(cli(server, out, err).execute("review", "9")).isZero();
        assertThat(cli(server, out, err).execute("recommendations")).isZero();
    }

    @Test
    void handlesMissingFileCompilationErrorAndApiExceptionExitCodes() throws IOException {
        HttpServer server = startServer();
        try {
            StringWriter out = new StringWriter();
            StringWriter err = new StringWriter();
            Path missing = tempDir.resolve("Nope.java");
            assertThat(cli(server, out, err).execute("submit", "1", missing.toString()))
                    .isEqualTo(2);

            Path broken = tempDir.resolve("Solution.java");
            Files.writeString(broken, "\uFEFFpublic class Solution {}");
            assertThat(cli(server, out, err).execute("submit", "1", broken.toString())).isZero();
            assertThat(out.toString()).contains("Compiler Output:").contains("[NOT ANALYZED]");

            assertThat(cli(server, out, err).execute("quality", "401")).isEqualTo(3);
            assertThat(cli(server, out, err).execute("quality", "403")).isEqualTo(1);
            assertThat(err.toString()).contains("[HTTP 401]").contains("[HTTP 403]");
        } finally {
            server.stop(0);
        }
    }

    private CommandLine cli(HttpServer server, StringWriter out, StringWriter err) {
        SessionStore store = new SessionStore(tempDir.resolve("cfg"));
        store.updateBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
        CodeArenaApiClient client = new CodeArenaApiClient(store);
        CliContext.CliIo io =
                new CliContext.CliIo(
                        new PrintWriter(out, true),
                        new PrintWriter(err, true),
                        prompt -> "pw",
                        CliRenderers.defaults());
        return CodeArenaCliApplication.createCommandLine(
                new CliContext(store, client, new SubmissionPoller(client, 0L, 2), io));
    }

    private HttpServer startServer() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        registerCatalogRoutes(server);
        registerSubmissionRoutes(server);
        registerLearningRoutes(server);
        server.start();
        return server;
    }

    private void registerCatalogRoutes(HttpServer server) {
        String topics =
                "[{\"id\":1,\"code\":\"arrays\",\"name\":\"Arrays\",\"description\":\"D\"}]";
        String detail =
                "{\"id\":1,\"slug\":\"p1\",\"title\":\"Crate\",\"difficulty\":\"EASY\","
                        + "\"difficultyRating\":1000,\"descriptionMd\":\"Desc\","
                        + "\"constraints\":[\"1<=n\"],\"topics\":[],\"sampleTestCases\":["
                        + "{\"id\":1,\"visibility\":\"SAMPLE\",\"input\":\"1\","
                        + "\"expectedOutput\":\"1\",\"sortOrder\":1}],\"timeLimitMs\":2000,"
                        + "\"memoryLimitKb\":262144,\"comparisonPolicy\":\"TRIMMED_LINES\","
                        + "\"starterCode\":\"public class Solution {}\"}";
        server.createContext("/api/topics", ex -> write(ex, 200, topics));
        server.createContext("/api/problems/1/hints", ex -> write(ex, 200, hintJson()));
        server.createContext("/api/problems/1", ex -> write(ex, 200, detail));
    }

    private void registerSubmissionRoutes(HttpServer server) {
        String summary = compilationSummaryJson();
        String result = compilationResultJson();
        String quality =
                "{\"submissionId\":9,\"analyzed\":false,\"qualityScore\":null,"
                        + "\"totalIssues\":0,\"advisoryNote\":\"Not parsed.\",\"findings\":[]}";
        server.createContext("/api/submissions/9/ai-review", ex -> write(ex, 200, reviewJson()));
        server.createContext("/api/submissions/9/result", ex -> write(ex, 200, result));
        server.createContext("/api/submissions/9/quality", ex -> write(ex, 200, quality));
        server.createContext("/api/submissions/9", ex -> write(ex, 200, summary));
        server.createContext("/api/submissions/401/quality", ex -> write(ex, 401, "{}"));
        server.createContext("/api/submissions/403/quality", ex -> write(ex, 403, "{}"));
        server.createContext("/api/submissions", ex -> handleSubmissionsRoot(ex, summary));
    }

    private void handleSubmissionsRoot(HttpExchange ex, String summary) throws IOException {
        String body =
                ex.getRequestMethod().equals("POST")
                        ? "{\"submissionId\":9,\"status\":\"QUEUED\",\"message\":\"ok\"}"
                        : "{\"items\":["
                                + summary
                                + "],\"page\":0,\"size\":20,\"totalElements\":1,\"totalPages\":1}";
        write(ex, 202, body);
    }

    private String compilationSummaryJson() {
        return "{\"submissionId\":9,\"problemId\":1,\"problemTitle\":\"Crate\","
                + "\"status\":\"COMPILATION_ERROR\",\"passedTestCases\":0,"
                + "\"totalTestCases\":0,\"executionTimeMs\":0,\"memoryUsedKb\":0,"
                + "\"createdAt\":\"2026-01-01T00:00:00Z\"}";
    }

    private String compilationResultJson() {
        return "{\"submissionId\":9,\"problemId\":1,\"status\":\"COMPILATION_ERROR\","
                + "\"passedTestCases\":0,\"totalTestCases\":0,\"executionTimeMs\":0,"
                + "\"memoryUsedKb\":0,\"compilerOutput\":\"syntax error\","
                + "\"testCaseResults\":[],\"createdAt\":\"2026-01-01T00:00:00Z\"}";
    }

    private void registerLearningRoutes(HttpServer server) {
        String recs =
                "{\"userId\":1,\"recommendations\":[{\"topicCode\":\"arrays\","
                        + "\"topicName\":\"Arrays\",\"reason\":\"streak 2\","
                        + "\"suggestedConcepts\":[\"prefix\"],\"recommendedDifficulty\":\"EASY\","
                        + "\"recommendedProblems\":[]}],\"studyRoadmapSummary\":\"Review arrays.\","
                        + "\"roadmapSource\":\"FALLBACK_DETERMINISTIC\"}";
        server.createContext("/api/users/me/recommendations", ex -> write(ex, 200, recs));
    }

    private String hintJson() {
        return "{\"problemId\":1,\"hintLevel\":2,\"mode\":\"HINT\","
                + "\"source\":\"FALLBACK_DETERMINISTIC\",\"guidanceMessage\":\"Try map.\","
                + "\"guidingQuestions\":[\"Why?\"],\"suggestedConcepts\":[\"Arrays\"],"
                + "\"advisoryNote\":\"Advisory.\"}";
    }

    private String reviewJson() {
        return "{\"submissionId\":9,\"source\":\"FALLBACK_DETERMINISTIC\","
                + "\"summary\":\"Done.\",\"complexityAssessment\":\"O(n)\","
                + "\"improvementSuggestions\":[\"Remove unused var\"],\"advisoryNote\":\"Adv.\"}";
    }

    private void write(HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
