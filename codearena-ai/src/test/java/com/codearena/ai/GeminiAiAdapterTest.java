package com.codearena.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.contracts.learning.AiProviderType;
import com.codearena.contracts.learning.CoachMode;
import com.codearena.contracts.problem.Difficulty;
import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.domain.exception.AiProviderUnavailableException;
import com.codearena.domain.learning.AiCodeReviewResult;
import com.codearena.domain.learning.AiGuidanceResult;
import com.codearena.domain.learning.CoachPromptContext;
import com.codearena.domain.learning.CodeReviewPromptContext;
import com.codearena.domain.learning.TopicRecommendation;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class GeminiAiAdapterTest {

    private static final String OK_GEMINI_BODY =
            "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":"
                    + "\"{\\\"guidanceMessage\\\":\\\"Use a lookup table\\\","
                    + "\\\"guidingQuestions\\\":[\\\"What key?\\\"],"
                    + "\\\"suggestedConcepts\\\":[\\\"HashMap\\\"]}\"}]}}]}";

    private static final String THOUGHT_PART_BODY =
            "{\"candidates\":[{\"content\":{\"parts\":["
                    + "{\"thought\":true,\"text\":\"Let me think step by step...\"},"
                    + "{\"text\":\"{\\\"guidanceMessage\\\":\\\"Try prefix sums\\\","
                    + "\\\"guidingQuestions\\\":[\\\"What repeats?\\\"],"
                    + "\\\"suggestedConcepts\\\":[\\\"Prefix Sum\\\"]}\"}"
                    + "]}}]}";

    private static final String FENCED_PROSE_BODY =
            "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":"
                    + "\"Here is your hint:\\n```json\\n"
                    + "{\\\"guidanceMessage\\\":\\\"Focus on invariants\\\"}\\n"
                    + "```\\nHope that helps!\"}]}}]}";

    private static final String MINIMAL_REVIEW_BODY =
            "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":"
                    + "\"{\\\"summary\\\":\\\"Clean pass\\\"}\"}]}}]}";

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    void sendsApiKeyStrictlyInHeaderAndValidV1BetaRequestPayload() throws IOException {
        CapturedRequest captured = new CapturedRequest();
        HttpServer server = startServer(200, OK_GEMINI_BODY, captured);
        try {
            GeminiAiAdapter adapter = newAdapter(baseUrl(server), "secret-key-123");

            AiGuidanceResult result = adapter.generateGuidance(samplePrompt());

            assertThat(captured.keyHeader.get()).isEqualTo("secret-key-123");
            assertThat(captured.query.get()).isNullOrEmpty();
            assertValidV1BetaPayload(captured.body.get());
            assertThat(result.guidanceMessage()).isEqualTo("Use a lookup table");
            assertThat(result.suggestedConcepts()).containsExactly("HashMap");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void skipsThoughtPartsAndExtractsActualJsonAnswer() throws IOException {
        CapturedRequest captured = new CapturedRequest();
        HttpServer server = startServer(200, THOUGHT_PART_BODY, captured);
        try {
            GeminiAiAdapter adapter = newAdapter(baseUrl(server), "secret-key-123");

            AiGuidanceResult result = adapter.generateGuidance(samplePrompt());

            assertThat(result.guidanceMessage()).isEqualTo("Try prefix sums");
            assertThat(result.guidingQuestions()).containsExactly("What repeats?");
            assertThat(result.suggestedConcepts()).containsExactly("Prefix Sum");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void stripsMarkdownCodeFencesAndToleratesMissingOptionalFields() throws IOException {
        CapturedRequest captured = new CapturedRequest();
        HttpServer server = startServer(200, FENCED_PROSE_BODY, captured);
        try {
            GeminiAiAdapter adapter = newAdapter(baseUrl(server), "secret-key-123");

            AiGuidanceResult result = adapter.generateGuidance(samplePrompt());

            assertThat(result.guidanceMessage()).isEqualTo("Focus on invariants");
            assertThat(result.guidingQuestions()).isEmpty();
            assertThat(result.suggestedConcepts()).isEmpty();
        } finally {
            server.stop(0);
        }
    }

    @Test
    void toleratesMissingOptionalFieldsInCodeReview() throws IOException {
        CapturedRequest captured = new CapturedRequest();
        HttpServer server = startServer(200, MINIMAL_REVIEW_BODY, captured);
        try {
            GeminiAiAdapter adapter = newAdapter(baseUrl(server), "secret-key-123");
            CodeReviewPromptContext ctx =
                    new CodeReviewPromptContext(
                            "Crate Pair",
                            SubmissionStatus.ACCEPTED,
                            5,
                            5,
                            "public class Solution {}",
                            List.of());

            AiCodeReviewResult review = adapter.generateCodeReview(ctx);

            assertThat(review.summary()).isEqualTo("Clean pass");
            assertThat(review.complexityAssessment()).isEqualTo("Complexity not specified.");
            assertThat(review.improvementSuggestions()).isEmpty();
        } finally {
            server.stop(0);
        }
    }

    @Test
    void retriesTransientServiceUnavailableAndSucceeds() throws IOException {
        AtomicInteger callCount = new AtomicInteger(0);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(
                "/",
                exchange -> {
                    int attempt = callCount.incrementAndGet();
                    int status = attempt == 1 ? 503 : 200;
                    String body = attempt == 1 ? "{\"error\":\"busy\"}" : OK_GEMINI_BODY;
                    respond(exchange, status, body, new CapturedRequest());
                });
        server.start();
        try {
            GeminiAiAdapter adapter = newAdapter(baseUrl(server), "secret-key-123");

            AiGuidanceResult result = adapter.generateGuidance(samplePrompt());

            assertThat(callCount.get()).isEqualTo(2);
            assertThat(result.guidanceMessage()).isEqualTo("Use a lookup table");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void throwsUnavailableOnBlankKeyAndHttpErrors() throws IOException {
        GeminiAiAdapter noKey = newAdapter("http://127.0.0.1:1", "");
        HttpServer server429 = startServer(429, "{\"error\":\"rate\"}", new CapturedRequest());
        try {
            GeminiAiAdapter rateLimited = newAdapter(baseUrl(server429), "secret");

            assertThatThrownBy(() -> noKey.generateGuidance(samplePrompt()))
                    .isInstanceOf(AiProviderUnavailableException.class);
            assertThatThrownBy(() -> rateLimited.generateGuidance(samplePrompt()))
                    .isInstanceOf(AiProviderUnavailableException.class);
        } finally {
            server429.stop(0);
        }
    }

    @Test
    void generatesRoadmapSummaryHandlesTrailingSlashAndReportsFailures() throws IOException {
        String okText = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Focus.\"}]}}]}";
        HttpServer okServer = startServer(200, okText, new CapturedRequest());
        HttpServer badServer = startServer(200, "{not-json", new CapturedRequest());
        try {
            GeminiAiAdapter adapter = newAdapter(baseUrl(okServer) + "/", "secret-key-123");
            TopicRecommendation rec =
                    new TopicRecommendation(
                            "arrays", "Arrays", "streak", List.of(), Difficulty.EASY, List.of());
            assertThat(adapter.generateRoadmapSummary(List.of(rec))).isEqualTo("Focus.");

            GeminiAiAdapter badParser = newAdapter(baseUrl(badServer), "secret-key-123");
            assertThatThrownBy(() -> badParser.generateGuidance(samplePrompt()))
                    .isInstanceOf(AiProviderUnavailableException.class);
            GeminiAiAdapter unreachable = newAdapter("http://127.0.0.1:19997", "secret");
            assertThatThrownBy(() -> unreachable.generateGuidance(samplePrompt()))
                    .isInstanceOf(AiProviderUnavailableException.class);
        } finally {
            okServer.stop(0);
            badServer.stop(0);
        }
    }

    @Test
    void logsAndRethrowsWhenStructuredGuidanceJsonIsMissingFields() throws IOException {
        String body = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{}\"}]}}]}";
        HttpServer server = startServer(200, body, new CapturedRequest());
        try {
            GeminiAiAdapter adapter = newAdapter(baseUrl(server), "secret-key-123");
            assertThatThrownBy(() -> adapter.generateGuidance(samplePrompt()))
                    .isInstanceOf(AiProviderUnavailableException.class);
        } finally {
            server.stop(0);
        }
    }

    private void assertValidV1BetaPayload(String rawBody) {
        JsonNode root = jsonMapper.readTree(rawBody);
        assertThat(root.path("system_instruction").path("parts").path(0).path("text").asString())
                .isNotBlank();
        assertThat(root.path("contents").path(0).path("role").asString()).isEqualTo("user");
        assertThat(root.path("contents").path(0).path("parts").path(0).path("text").asString())
                .isNotBlank();
        assertThat(root.path("generationConfig").path("responseMimeType").asString())
                .isEqualTo("application/json");
        assertThat(root.path("generationConfig").path("temperature").asDouble()).isEqualTo(0.3);
    }

    private GeminiAiAdapter newAdapter(String baseUrl, String apiKey) {
        AiClientConfig cfg =
                new AiClientConfig(
                        AiProviderType.GEMINI, baseUrl, apiKey, "gemini-3.8-flash", 2, 3);
        return new GeminiAiAdapter(cfg, new PromptSanitizer());
    }

    private CoachPromptContext samplePrompt() {
        return new CoachPromptContext(
                "Crate Pair", "Find pair", List.of("Arrays"), 1, CoachMode.HINT, "help");
    }

    private HttpServer startServer(int status, String body, CapturedRequest captured)
            throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> respond(exchange, status, body, captured));
        server.start();
        return server;
    }

    private void respond(HttpExchange exchange, int status, String body, CapturedRequest captured)
            throws IOException {
        captured.keyHeader.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
        captured.query.set(exchange.getRequestURI().getRawQuery());
        captured.body.set(
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String baseUrl(HttpServer server) {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private static final class CapturedRequest {
        private final AtomicReference<String> keyHeader = new AtomicReference<>("");
        private final AtomicReference<String> query = new AtomicReference<>("");
        private final AtomicReference<String> body = new AtomicReference<>("");
    }
}
