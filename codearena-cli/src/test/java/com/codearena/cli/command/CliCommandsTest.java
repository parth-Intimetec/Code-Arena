package com.codearena.cli.command;

import static org.assertj.core.api.Assertions.assertThat;

import com.codearena.cli.CodeArenaCliApplication;
import com.codearena.cli.client.CodeArenaApiClient;
import com.codearena.cli.session.SessionStore;
import com.codearena.cli.shell.ArenaReplShell;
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
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

class CliCommandsTest {

    private final AtomicReference<String> lastSubmissionBody = new AtomicReference<>("");

    @TempDir Path tempDir;

    @Test
    void rendersCatalogStarterAndOverwriteGuard() throws IOException {
        HttpServer server = startMockServer();
        try {
            StringWriter out = new StringWriter();
            StringWriter err = new StringWriter();
            Path target = tempDir.resolve("Solution.java");

            assertThat(buildCli(server, out, err).execute("problems", "--difficulty", "EASY"))
                    .isZero();
            assertThat(out.toString()).contains("warehouse-crate-pair").contains("EASY");
            assertStarterGuard(server, target, out, err);
        } finally {
            server.stop(0);
        }
    }

    private void assertStarterGuard(
            HttpServer server, Path target, StringWriter out, StringWriter err) throws IOException {
        assertThat(buildCli(server, out, err).execute("starter", "1", "--out", target.toString()))
                .isZero();
        assertThat(Files.readString(target)).contains("public class Solution");
        assertThat(buildCli(server, out, err).execute("starter", "1", "--out", target.toString()))
                .isEqualTo(2);
        assertThat(err.toString()).contains("already exists");
        assertThat(
                        buildCli(server, out, err)
                                .execute("starter", "1", "--out", target.toString(), "--force"))
                .isZero();
    }

    @Test
    void submitsFileRendersRedactedResultAndQualityReport() throws IOException {
        HttpServer server = startMockServer();
        try {
            Path source = tempDir.resolve("Solution.java");
            Files.writeString(source, "public class Solution {}");
            StringWriter out = new StringWriter();
            StringWriter err = new StringWriter();

            int exitCode = buildCli(server, out, err).execute("submit", "1", source.toString());

            assertThat(exitCode).isZero();
            assertThat(out.toString())
                    .contains("[ACCEPTED]")
                    .contains("[REDACTED]")
                    .contains("Code Quality Score: 85/100")
                    .contains("UNUSED_LOCAL_VARIABLE");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void submitsNestedRelativePathWithBaseFileNameAndPreservesReplBackslashes() throws IOException {
        HttpServer server = startMockServer();
        try {
            Path nestedDir = Files.createDirectories(tempDir.resolve("dir").resolve("sub"));
            Path source = nestedDir.resolve("Solution.java");
            Files.writeString(source, "public class Solution {}");
            String nestedArg =
                    tempDir.resolve("dir")
                            .resolve("..")
                            .resolve("dir")
                            .resolve("sub")
                            .resolve("Solution.java")
                            .toString();

            int exitCode =
                    buildCli(server, new StringWriter(), new StringWriter())
                            .execute("submit", "1", nestedArg);

            assertThat(exitCode).isZero();
            assertThat(lastSubmissionBody.get()).contains("\"fileName\":\"Solution.java\"");
            assertThat(ArenaReplShell.createParser().parse("submit 1 .\\Solution.java", 0).words())
                    .containsExactly("submit", "1", ".\\Solution.java");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void rendersCoachAiBadgeProgressAndLeaderboard() throws IOException {
        HttpServer server = startMockServer();
        try {
            StringWriter out = new StringWriter();
            StringWriter err = new StringWriter();

            assertThat(
                            buildCli(server, out, err)
                                    .execute("coach", "1", "--level", "1", "--message", "help"))
                    .isZero();
            assertThat(buildCli(server, out, err).execute("progress")).isZero();
            assertThat(buildCli(server, out, err).execute("leaderboard")).isZero();

            assertThat(out.toString())
                    .contains("[AI] Coach")
                    .contains("Think about complements.")
                    .contains("Rating: 1210")
                    .contains("RANK")
                    .contains("alice");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void handlesUnknownCommandCleanlyAndKeepsReplAlive() {
        StringWriter out = new StringWriter();
        StringWriter err = new StringWriter();
        CliContext context = buildContext(out, err, "http://127.0.0.1:9");

        int hintsExit = CodeArenaCliApplication.createCommandLine(context).execute("hints");
        int unknownExit = CodeArenaCliApplication.createCommandLine(context).execute("unknowncmd");
        boolean keepRunning =
                new ArenaReplShell(context).dispatchWords(context, List.of("hints"), () -> {});

        assertThat(hintsExit).isNotZero();
        assertThat(unknownExit).isNotZero();
        assertThat(keepRunning).isTrue();
        assertThat(err.toString())
                .contains("Unmatched argument")
                .contains("hint")
                .doesNotContain("Exception in thread")
                .doesNotContain("NoClassDefFoundError");
    }

    private CliContext buildContext(StringWriter out, StringWriter err, String baseUrl) {
        SessionStore store = new SessionStore(tempDir.resolve("cfg-repl"));
        store.updateBaseUrl(baseUrl);
        CodeArenaApiClient client = new CodeArenaApiClient(store);
        SubmissionPoller poller = new SubmissionPoller(client, 0L, 1);
        CliContext.CliIo io =
                new CliContext.CliIo(
                        new PrintWriter(out, true),
                        new PrintWriter(err, true),
                        prompt -> "secret",
                        CliRenderers.defaults());
        return new CliContext(store, client, poller, io);
    }

    private CommandLine buildCli(HttpServer server, StringWriter out, StringWriter err) {
        SessionStore store = new SessionStore(tempDir.resolve("cfg"));
        store.updateBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
        CodeArenaApiClient client = new CodeArenaApiClient(store);
        SubmissionPoller poller = new SubmissionPoller(client, 0L, 3);
        CliContext.CliIo io =
                new CliContext.CliIo(
                        new PrintWriter(out, true),
                        new PrintWriter(err, true),
                        prompt -> "secret",
                        CliRenderers.defaults());
        return CodeArenaCliApplication.createCommandLine(new CliContext(store, client, poller, io));
    }

    private HttpServer startMockServer() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        registerCatalogRoutes(server);
        registerSubmissionRoutes(server);
        registerLearningRoutes(server);
        server.start();
        return server;
    }

    private void registerCatalogRoutes(HttpServer server) {
        String starter =
                "{\"problemId\":1,\"slug\":\"warehouse-crate-pair\","
                        + "\"fileName\":\"Solution.java\","
                        + "\"starterCode\":\"public class Solution {}\"}";
        String coach =
                "{\"problemId\":1,\"hintLevel\":1,\"mode\":\"GUIDED\",\"source\":\"AI\","
                        + "\"guidanceMessage\":\"Think about complements.\","
                        + "\"guidingQuestions\":[\"What key?\"],"
                        + "\"suggestedConcepts\":[\"HashMap\"],\"advisoryNote\":\"Advisory.\"}";
        String problems =
                "{\"items\":[{\"id\":1,\"slug\":\"warehouse-crate-pair\","
                        + "\"title\":\"Warehouse Crate Pair\",\"difficulty\":\"EASY\","
                        + "\"difficultyRating\":1000,\"topics\":[{\"id\":1,\"code\":\"arrays\","
                        + "\"name\":\"Arrays\",\"description\":\"Array problems\"}],"
                        + "\"active\":true}],\"page\":0,\"size\":20,\"totalElements\":1,"
                        + "\"totalPages\":1}";
        server.createContext("/api/problems/1/starter", ex -> write(ex, 200, starter));
        server.createContext("/api/problems/1/coach", ex -> write(ex, 200, coach));
        server.createContext("/api/problems", ex -> write(ex, 200, problems));
    }

    private void registerSubmissionRoutes(HttpServer server) {
        String quality =
                "{\"submissionId\":9,\"analyzed\":true,\"qualityScore\":85,\"totalIssues\":1,"
                        + "\"advisoryNote\":\"Static only.\",\"findings\":[{\"ruleCode\":"
                        + "\"UNUSED_LOCAL_VARIABLE\",\"category\":\"UNUSED_CODE\",\"severity\":"
                        + "\"LOW\",\"lineNumber\":5,\"message\":\"Unused var\","
                        + "\"suggestion\":\"Remove it\"}]}";
        String summary =
                "{\"submissionId\":9,\"problemId\":1,\"problemTitle\":\"Crate\","
                        + "\"status\":\"ACCEPTED\",\"passedTestCases\":2,\"totalTestCases\":2,"
                        + "\"executionTimeMs\":15,\"memoryUsedKb\":512,"
                        + "\"createdAt\":\"2026-01-01T00:00:00Z\"}";
        String accepted = "{\"submissionId\":9,\"status\":\"QUEUED\",\"message\":\"ok\"}";
        server.createContext(
                "/api/submissions/9/result", ex -> write(ex, 200, submissionResultJson()));
        server.createContext("/api/submissions/9/quality", ex -> write(ex, 200, quality));
        server.createContext("/api/submissions/9", ex -> write(ex, 200, summary));
        server.createContext(
                "/api/submissions",
                ex -> {
                    lastSubmissionBody.set(
                            new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                    write(ex, 202, accepted);
                });
    }

    private String submissionResultJson() {
        return "{\"submissionId\":9,\"problemId\":1,\"status\":\"ACCEPTED\","
                + "\"passedTestCases\":2,\"totalTestCases\":2,\"executionTimeMs\":15,"
                + "\"memoryUsedKb\":512,\"testCaseResults\":[{\"testCaseId\":1,"
                + "\"visibility\":\"SAMPLE\",\"verdict\":\"PASSED\",\"executionTimeMs\":10,"
                + "\"memoryUsedKb\":256,\"input\":\"1 2\",\"expectedOutput\":\"3\","
                + "\"actualOutput\":\"3\"},{\"testCaseId\":2,\"visibility\":\"HIDDEN\","
                + "\"verdict\":\"PASSED\",\"executionTimeMs\":5,\"memoryUsedKb\":256}]}";
    }

    private void registerLearningRoutes(HttpServer server) {
        server.createContext(
                "/api/users/me/progress",
                ex ->
                        write(
                                ex,
                                200,
                                "{\"userId\":1,\"username\":\"alice\",\"currentRating\":1210,"
                                        + "\"rank\":1,\"totalAttempted\":2,\"totalSolved\":1,"
                                        + "\"acceptanceRate\":0.5,"
                                        + "\"difficultyBreakdown\":{\"easySolved\":1,"
                                        + "\"mediumSolved\":0,\"hardSolved\":0},"
                                        + "\"topicPerformance\":[]}"));
        server.createContext(
                "/api/leaderboard",
                ex ->
                        write(
                                ex,
                                200,
                                "{\"items\":[{\"rank\":1,\"userId\":1,\"username\":\"alice\","
                                        + "\"rating\":1210,\"problemsSolved\":1}],"
                                        + "\"page\":0,\"size\":20,\"totalElements\":1,"
                                        + "\"totalPages\":1}"));
    }

    private void write(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
