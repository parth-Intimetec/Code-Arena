package com.codearena.cli.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.cli.command.SubmissionPoller;
import com.codearena.cli.session.SessionStore;
import com.codearena.contracts.identity.LoginRequest;
import com.codearena.contracts.submission.SubmissionSummaryResponse;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CodeArenaApiClientTest {

    private static final String TOKEN_JSON =
            "{\"accessToken\":\"fresh-acc\",\"refreshToken\":\"fresh-ref\","
                    + "\"tokenType\":\"Bearer\",\"accessTokenExpiresInSeconds\":900,"
                    + "\"user\":{\"id\":1,\"username\":\"alice\",\"email\":\"a@b.c\","
                    + "\"role\":\"LEARNER\",\"status\":\"ACTIVE\",\"rating\":1200,"
                    + "\"createdAt\":\"2026-01-01T00:00:00Z\"}}";

    private static final String PROBLEM_DETAIL_JSON =
            "{\"title\":\"Rate Limit Exceeded\",\"status\":429,"
                    + "\"detail\":\"Too many submissions.\",\"errorCode\":\"RATE_LIMIT\"}";

    @TempDir Path tempDir;

    @Test
    void loginPersistsTokensAndAutoRefreshesOn401() throws IOException {
        AtomicInteger meCalls = new AtomicInteger(0);
        AtomicInteger refreshCalls = new AtomicInteger(0);
        HttpServer server = startAuthAndRefreshServer(meCalls, refreshCalls);
        try {
            SessionStore store = new SessionStore(tempDir);
            store.updateBaseUrl(baseUrl(server));
            CodeArenaApiClient client = new CodeArenaApiClient(store);

            client.login(new LoginRequest("alice", "secret123"));
            var profile = client.whoami();

            assertThat(profile.username()).isEqualTo("alice");
            assertThat(meCalls.get()).isEqualTo(2);
            assertThat(refreshCalls.get()).isEqualTo(1);
            assertThat(store.load().accessToken()).isEqualTo("fresh-acc");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void parsesRfc7807ProblemDetailIntoFriendlyError() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/topics", ex -> write(ex, 429, PROBLEM_DETAIL_JSON));
        server.start();
        try {
            SessionStore store = new SessionStore(tempDir);
            store.updateBaseUrl(baseUrl(server));
            CodeArenaApiClient client = new CodeArenaApiClient(store);

            assertThatThrownBy(client::listTopics)
                    .isInstanceOf(CliApiException.class)
                    .satisfies(ex -> {
                        CliApiException apiEx = (CliApiException) ex;
                        assertThat(apiEx.statusCode()).isEqualTo(429);
                        assertThat(apiEx.toFriendlyMessage())
                                .contains("[HTTP 429]")
                                .contains("[RATE_LIMIT]")
                                .contains("Too many submissions.");
                    });
        } finally {
            server.stop(0);
        }
    }

    @Test
    void pollerWaitsUntilSubmissionReachesTerminalVerdict() throws IOException {
        AtomicInteger calls = new AtomicInteger(0);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(
                "/api/submissions/7",
                ex ->
                        write(
                                ex,
                                200,
                                submissionStatusJson(
                                        calls.incrementAndGet() < 2 ? "RUNNING" : "ACCEPTED")));
        server.start();
        try {
            SessionStore store = new SessionStore(tempDir);
            store.updateBaseUrl(baseUrl(server));
            SubmissionPoller poller = new SubmissionPoller(new CodeArenaApiClient(store), 0L, 5);

            SubmissionSummaryResponse summary = poller.awaitTerminal(7L);

            assertThat(summary.status().name()).isEqualTo("ACCEPTED");
            assertThat(calls.get()).isEqualTo(2);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void reportsFriendlyNetworkErrorWithoutNullReason() {
        SessionStore store = new SessionStore(tempDir);
        store.updateBaseUrl("http://127.0.0.1:19999");
        CodeArenaApiClient client = new CodeArenaApiClient(store);

        assertThatThrownBy(client::listTopics)
                .isInstanceOf(CliApiException.class)
                .satisfies(ex -> {
                    String msg = ((CliApiException) ex).toFriendlyMessage();
                    assertThat(msg).contains("[NETWORK ERROR]").doesNotContain("(null)");
                });
    }

    private String submissionStatusJson(String status) {
        return "{\"submissionId\":7,\"problemId\":1,\"problemTitle\":\"Crate\",\"status\":\""
                + status
                + "\",\"passedTestCases\":5,\"totalTestCases\":5,"
                + "\"executionTimeMs\":40,\"memoryUsedKb\":1024,"
                + "\"createdAt\":\"2026-01-01T00:00:00Z\"}";
    }

    private HttpServer startAuthAndRefreshServer(AtomicInteger meCalls, AtomicInteger refreshCalls)
            throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/auth/login", ex -> writeCliToken(ex, refreshCalls, false));
        server.createContext("/api/auth/refresh", ex -> writeCliToken(ex, refreshCalls, true));
        server.createContext("/api/users/me", ex -> writeProfileAfterRefresh(ex, meCalls));
        server.start();
        return server;
    }

    private void writeCliToken(HttpExchange ex, AtomicInteger refreshCalls, boolean countRefresh)
            throws IOException {
        assertThat(ex.getRequestHeaders().getFirst("X-Client-Type")).isEqualTo("cli");
        if (countRefresh) {
            refreshCalls.incrementAndGet();
        }
        write(ex, 200, TOKEN_JSON);
    }

    private void writeProfileAfterRefresh(HttpExchange ex, AtomicInteger meCalls)
            throws IOException {
        if (meCalls.incrementAndGet() == 1) {
            write(ex, 401, "{\"title\":\"Unauthorized\",\"detail\":\"expired\"}");
            return;
        }
        String userJson =
                "{\"id\":1,\"username\":\"alice\",\"email\":\"a@b.c\","
                        + "\"role\":\"LEARNER\",\"status\":\"ACTIVE\",\"rating\":1200,"
                        + "\"createdAt\":\"2026-01-01T00:00:00Z\"}";
        write(ex, 200, userJson);
    }

    private void write(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String baseUrl(HttpServer server) {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }
}
