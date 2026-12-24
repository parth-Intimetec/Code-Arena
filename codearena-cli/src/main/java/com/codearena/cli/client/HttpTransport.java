package com.codearena.cli.client;

import com.codearena.cli.session.CliSession;
import com.codearena.cli.session.SessionStore;
import com.codearena.contracts.ApiRoutes;
import com.codearena.contracts.common.PageResponse;
import com.codearena.contracts.identity.AuthTokenResponse;
import com.codearena.contracts.identity.RefreshTokenRequest;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

public class HttpTransport {

    public static final Duration STANDARD_TIMEOUT = Duration.ofSeconds(15);
    public static final Duration AI_TIMEOUT = Duration.ofSeconds(90);
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);

    private final HttpClient httpClient;
    private final JsonMapper jsonMapper;
    private final SessionStore sessionStore;

    public HttpTransport(SessionStore sessionStore) {
        this.sessionStore = sessionStore;
        this.jsonMapper = JsonMapper.builder().build();
        this.httpClient = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
    }

    public String send(ApiRequestSpec spec) {
        HttpResponse<String> response = executeOnce(spec);
        if (response.statusCode() == 401 && canAttemptRefresh(spec)) {
            refreshSessionOrThrow();
            response = executeOnce(spec);
        }
        return unwrapOrThrow(response);
    }

    public String toJson(Object payload) {
        return jsonMapper.writeValueAsString(payload);
    }

    public <T> T readValue(String json, Class<T> targetType) {
        return jsonMapper.readValue(json, targetType);
    }

    public <T> List<T> readList(String json, Class<T> elementType) {
        JavaType type =
                jsonMapper.getTypeFactory().constructCollectionType(List.class, elementType);
        return jsonMapper.readValue(json, type);
    }

    public <T> PageResponse<T> readPage(String json, Class<T> elementType) {
        JavaType type =
                jsonMapper
                        .getTypeFactory()
                        .constructParametricType(PageResponse.class, elementType);
        return jsonMapper.readValue(json, type);
    }

    private HttpResponse<String> executeOnce(ApiRequestSpec spec) {
        CliSession session = sessionStore.load();
        HttpRequest request = buildRequest(session, spec);
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw CliApiException.network(session.baseUrl(), "request interrupted");
        } catch (IOException ex) {
            String reason =
                    (ex.getMessage() == null || ex.getMessage().isBlank())
                            ? ex.getClass().getSimpleName()
                            : ex.getMessage();
            throw CliApiException.network(session.baseUrl(), reason);
        }
    }

    private HttpRequest buildRequest(CliSession session, ApiRequestSpec spec) {
        URI uri = URI.create(session.baseUrl() + spec.path());
        HttpRequest.Builder builder =
                HttpRequest.newBuilder(uri)
                        .timeout(spec.timeout())
                        .header("Accept", "application/json")
                        .header("X-Client-Type", "cli");
        if (spec.authenticated() && session.isAuthenticated()) {
            builder.header("Authorization", "Bearer " + session.accessToken());
        }
        if (spec.jsonBody().isEmpty()) {
            return builder.method(spec.method(), HttpRequest.BodyPublishers.noBody()).build();
        }
        builder.header("Content-Type", "application/json");
        return builder.method(spec.method(), HttpRequest.BodyPublishers.ofString(spec.jsonBody()))
                .build();
    }

    private boolean canAttemptRefresh(ApiRequestSpec spec) {
        return spec.authenticated()
                && !spec.path().equals(ApiRoutes.AUTH_REFRESH)
                && sessionStore.load().hasRefreshToken();
    }

    private void refreshSessionOrThrow() {
        CliSession current = sessionStore.load();
        String payload = toJson(new RefreshTokenRequest(current.refreshToken()));
        ApiRequestSpec refreshSpec =
                ApiRequestSpec.postPublic(ApiRoutes.AUTH_REFRESH, payload, STANDARD_TIMEOUT);
        HttpResponse<String> response = executeOnce(refreshSpec);
        if (response.statusCode() < 200 || response.statusCode() > 299) {
            sessionStore.clearTokens();
            throw CliApiException.fromProblem(
                    401,
                    "Session Expired",
                    "Session expired. Please run 'login' again.",
                    "SESSION_EXPIRED");
        }
        AuthTokenResponse tokens = readValue(response.body(), AuthTokenResponse.class);
        sessionStore.save(
                current.withTokens(
                        tokens.accessToken(),
                        tokens.refreshToken(),
                        tokens.user().username(),
                        tokens.user().role().name()));
    }

    private String unwrapOrThrow(HttpResponse<String> response) {
        int status = response.statusCode();
        if (status >= 200 && status <= 299) {
            return response.body() == null ? "" : response.body();
        }
        throw parseProblem(status, response.body());
    }

    private CliApiException parseProblem(int status, String body) {
        if (body == null || body.isBlank()) {
            return CliApiException.fromProblem(status, "Request Failed", "HTTP " + status, "");
        }
        try {
            JsonNode root = jsonMapper.readTree(body);
            String title = readText(root, "title", "Request Failed");
            String detail = readText(root, "detail", "HTTP " + status);
            String code = readText(root, "errorCode", "");
            return CliApiException.fromProblem(status, title, detail, code);
        } catch (RuntimeException ignored) {
            return CliApiException.fromProblem(status, "Request Failed", body.trim(), "");
        }
    }

    private String readText(JsonNode node, String field, String fallback) {
        JsonNode child = node.path(field);
        return (child.isString() && !child.asString().isBlank()) ? child.asString() : fallback;
    }
}
