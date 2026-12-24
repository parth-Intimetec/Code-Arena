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
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

class AuthAndAdminCommandsTest {

    @TempDir Path tempDir;

    @Test
    void executesRegisterLoginWhoamiConfigLogoutAndRootUsage() throws IOException {
        HttpServer server = startServer();
        try {
            StringWriter out = new StringWriter();
            StringWriter err = new StringWriter();

            assertThat(cli(server, out, err).execute()).isZero();
            assertThat(cli(server, out, err).execute("config")).isZero();
            assertThat(cli(server, out, err).execute("config", "--url", baseUrl(server))).isZero();
            assertThat(
                            cli(server, out, err)
                                    .execute("register", "--username", "bob", "--email", "b@x.io"))
                    .isZero();
            assertThat(cli(server, out, err).execute("login", "--identifier", "bob")).isZero();
            assertThat(cli(server, out, err).execute("whoami")).isZero();
            assertThat(cli(server, out, err).execute("logout")).isZero();

            assertThat(out.toString())
                    .contains("Usage: arena")
                    .contains("Registered user 'bob'")
                    .contains("Logged in as bob")
                    .contains("b@x.io")
                    .contains("Logged out");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void executesAuthorAndAdminCommands() throws IOException {
        HttpServer server = startServer();
        try {
            StringWriter out = new StringWriter();
            StringWriter err = new StringWriter();
            runAuthorAndRuleCommands(server, out, err);
            assertThat(cli(server, out, err).execute("admin", "ai-status")).isZero();
            assertThat(cli(server, out, err).execute("admin", "ai-toggle", "--enabled", "false"))
                    .isZero();
            assertThat(out.toString())
                    .contains("Deactivated problem #1")
                    .contains("Activated problem #1")
                    .contains("UNUSED_LOCAL_VARIABLE")
                    .contains("penalty=10")
                    .contains("provider=GEMINI");
            assertThat(err.toString()).contains("Unknown rule code");
        } finally {
            server.stop(0);
        }
    }

    private void runAuthorAndRuleCommands(HttpServer server, StringWriter out, StringWriter err) {
        assertThat(cli(server, out, err).execute("author", "deactivate", "1")).isZero();
        assertThat(cli(server, out, err).execute("author", "activate", "1")).isZero();
        assertThat(cli(server, out, err).execute("admin", "rules")).isZero();
        assertThat(
                        cli(server, out, err)
                                .execute(
                                        "admin",
                                        "rule",
                                        "UNUSED_LOCAL_VARIABLE",
                                        "--enabled",
                                        "false",
                                        "--penalty",
                                        "10"))
                .isZero();
        assertThat(cli(server, out, err).execute("admin", "rule", "MISSING", "--enabled", "false"))
                .isEqualTo(2);
    }

    @Test
    void logoutClearsTokensEvenWhenServerReturnsError() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/auth/logout", ex -> write(ex, 500, "{\"detail\":\"down\"}"));
        server.start();
        try {
            SessionStore store = new SessionStore(tempDir.resolve("cfg-err"));
            store.updateBaseUrl(baseUrl(server));
            store.save(store.load().withTokens("a", "r", "bob", "LEARNER"));
            new CodeArenaApiClient(store).logout();
            assertThat(store.load().isAuthenticated()).isFalse();
        } finally {
            server.stop(0);
        }
    }

    private CommandLine cli(HttpServer server, StringWriter out, StringWriter err) {
        SessionStore store = new SessionStore(tempDir.resolve("cfg"));
        store.updateBaseUrl(baseUrl(server));
        CodeArenaApiClient client = new CodeArenaApiClient(store);
        CliContext.CliIo io =
                new CliContext.CliIo(
                        new PrintWriter(out, true),
                        new PrintWriter(err, true),
                        prompt -> "StrongPass1",
                        CliRenderers.defaults());
        return CodeArenaCliApplication.createCommandLine(
                new CliContext(store, client, new SubmissionPoller(client, 0L, 2), io));
    }

    private HttpServer startServer() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        registerAuthRoutes(server);
        registerAuthorAndAdminRoutes(server);
        server.start();
        return server;
    }

    private void registerAuthRoutes(HttpServer server) {
        String user =
                "{\"id\":1,\"username\":\"bob\",\"email\":\"b@x.io\",\"role\":\"ADMIN\","
                        + "\"status\":\"ACTIVE\",\"rating\":1200,"
                        + "\"createdAt\":\"2026-01-01T00:00:00Z\"}";
        String tok =
                "{\"accessToken\":\"a\",\"refreshToken\":\"r\",\"tokenType\":\"Bearer\","
                        + "\"accessTokenExpiresInSeconds\":900,\"user\":"
                        + user
                        + "}";
        server.createContext("/api/auth/register", ex -> write(ex, 201, user));
        server.createContext("/api/auth/login", ex -> write(ex, 200, tok));
        server.createContext("/api/auth/logout", ex -> write(ex, 204, ""));
        server.createContext("/api/users/me", ex -> write(ex, 200, user));
    }

    private void registerAuthorAndAdminRoutes(HttpServer server) {
        String prob =
                "{\"id\":1,\"slug\":\"p1\",\"title\":\"P\",\"difficulty\":\"EASY\","
                        + "\"difficultyRating\":1000,\"topics\":[],\"active\":";
        String rule =
                "{\"ruleCode\":\"UNUSED_LOCAL_VARIABLE\",\"category\":\"UNUSED_CODE\","
                        + "\"description\":\"desc\",\"defaultSeverity\":\"LOW\","
                        + "\"penaltyPoints\":10,\"enabled\":false,\"configJson\":\"{}\","
                        + "\"updatedAt\":\"2026-01-01T00:00:00Z\"}";
        String ai =
                "{\"provider\":\"GEMINI\",\"enabled\":false,\"circuitBreakerState\":\"CLOSED\"}";
        server.createContext(
                "/api/author/problems/1/deactivate", ex -> write(ex, 200, prob + "false}"));
        server.createContext(
                "/api/author/problems/1/activate", ex -> write(ex, 200, prob + "true}"));
        server.createContext(
                "/api/admin/quality-rules/UNUSED_LOCAL_VARIABLE", ex -> write(ex, 200, rule));
        server.createContext("/api/admin/quality-rules", ex -> write(ex, 200, "[" + rule + "]"));
        server.createContext("/api/admin/ai/status", ex -> write(ex, 200, ai));
    }

    private void write(HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        if (status == 204) {
            ex.sendResponseHeaders(status, -1);
            ex.close();
            return;
        }
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String baseUrl(HttpServer server) {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }
}
