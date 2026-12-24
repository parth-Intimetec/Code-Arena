package com.codearena.cli.format;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.cli.client.CliApiException;
import com.codearena.cli.client.CodeArenaApiClient;
import com.codearena.cli.command.CliContext;
import com.codearena.cli.command.CliRenderers;
import com.codearena.cli.command.SubmissionPoller;
import com.codearena.cli.session.SessionStore;
import com.codearena.cli.shell.ArenaReplShell;
import com.codearena.contracts.common.PageResponse;
import com.codearena.contracts.learning.DifficultyBreakdownResponse;
import com.codearena.contracts.learning.TopicPerformanceResponse;
import com.codearena.contracts.learning.UserProgressResponse;
import com.codearena.contracts.quality.SubmissionQualityReportResponse;
import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.contracts.submission.SubmissionSummaryResponse;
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
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RendererAndShellTest {

    @TempDir Path tempDir;

    @Test
    void coversEmptyAndEdgeRendererStatesAndTableTruncation() {
        AsciiTable table = AsciiTable.of("COL").addRow("line1\nline2 " + "x".repeat(80));
        assertThat(table.render()).contains("...");

        CatalogRenderer catalog = new CatalogRenderer();
        assertThat(catalog.renderTopics(List.of())).contains("No topics");
        assertThat(catalog.renderProblemList(emptyPage())).contains("No problems");

        SubmissionRenderer sub = new SubmissionRenderer();
        assertThat(sub.renderSummaryList(emptyPage())).contains("No submissions");
        assertThat(sub.renderSummary(sampleSummary())).contains("Submission #1");
        assertThat(sub.renderQuality(cleanQuality())).contains("No static quality issues");

        LearningRenderer learning = new LearningRenderer();
        assertThat(learning.renderLeaderboard(emptyPage())).contains("empty");
        assertThat(learning.renderProgress(sampleProgress())).contains("arrays");
    }

    @Test
    void coversReplBannerAndWordDispatchWithoutTty() {
        StringWriter out = new StringWriter();
        SessionStore store = new SessionStore(tempDir.resolve("repl"));
        CliContext ctx = buildContext(store, out);
        ArenaReplShell shell = new ArenaReplShell(ctx);
        AtomicBoolean cleared = new AtomicBoolean(false);

        shell.printBanner(ctx.io().out());
        assertThat(shell.dispatchWords(ctx, List.of(), () -> cleared.set(true))).isTrue();
        assertThat(shell.dispatchWords(ctx, List.of("clear"), () -> cleared.set(true))).isTrue();
        assertThat(cleared.get()).isTrue();
        assertThat(shell.dispatchWords(ctx, List.of("config"), () -> {})).isTrue();
        assertThat(shell.dispatchWords(ctx, List.of("quit"), () -> {})).isFalse();
        assertThat(out.toString())
                .contains("CodeArena Interactive Shell")
                .contains("Backend URL:")
                .contains("Bye.");
    }

    @Test
    void handlesFailedRefreshCorruptSessionAndNonJsonErrorBodies() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/users/me", ex -> write(ex, 401, "plain text error"));
        server.createContext("/api/auth/refresh", ex -> write(ex, 401, ""));
        server.createContext("/api/topics", ex -> write(ex, 502, "gateway down"));
        server.start();
        try {
            SessionStore store = new SessionStore(tempDir.resolve("bad"));
            Files.createDirectories(store.sessionFile().getParent());
            Files.writeString(store.sessionFile(), "{corrupt");
            assertThat(store.load().isAuthenticated()).isFalse();

            store.updateBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
            store.save(store.load().withTokens("old", "old-ref", "alice", "LEARNER"));
            CodeArenaApiClient client = new CodeArenaApiClient(store);

            assertThatThrownBy(client::whoami)
                    .isInstanceOf(CliApiException.class)
                    .hasMessageContaining("Session expired");
            assertThat(store.load().isAuthenticated()).isFalse();
            assertThatThrownBy(client::listTopics)
                    .isInstanceOf(CliApiException.class)
                    .hasMessageContaining("gateway down");
        } finally {
            server.stop(0);
        }
    }

    private CliContext buildContext(SessionStore store, StringWriter out) {
        CodeArenaApiClient client = new CodeArenaApiClient(store);
        PrintWriter writer = new PrintWriter(out, true);
        CliContext.CliIo io =
                new CliContext.CliIo(writer, writer, p -> "pw", CliRenderers.defaults());
        return new CliContext(store, client, new SubmissionPoller(client, 0L, 1), io);
    }

    private <T> PageResponse<T> emptyPage() {
        return new PageResponse<>(List.of(), 0, 20, 0, 0);
    }

    private SubmissionSummaryResponse sampleSummary() {
        return new SubmissionSummaryResponse(
                1L, 1L, "Crate", SubmissionStatus.ACCEPTED, 5, 5, 20, 1024, Instant.EPOCH, null);
    }

    private SubmissionQualityReportResponse cleanQuality() {
        return new SubmissionQualityReportResponse(1L, true, 100, 0, "Advisory.", List.of());
    }

    private UserProgressResponse sampleProgress() {
        return new UserProgressResponse(
                1L,
                "alice",
                1210,
                1,
                1,
                1,
                1.0,
                new DifficultyBreakdownResponse(1, 0, 0),
                List.of(new TopicPerformanceResponse("arrays", "Arrays", 1, 1, 1.0, 0)));
    }

    private void write(HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) {
            try (OutputStream os = ex.getResponseBody()) {
                os.write(bytes);
            }
        }
        ex.close();
    }
}
