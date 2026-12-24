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
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class OpenAiCompatibleAiAdapterTest {

    private static final String OK_OPENAI_BODY =
            "{\"choices\":[{\"message\":{\"content\":"
                    + "\"{\\\"guidanceMessage\\\":\\\"Track window start\\\","
                    + "\\\"guidingQuestions\\\":[\\\"When shrink?\\\"],"
                    + "\\\"suggestedConcepts\\\":[\\\"Sliding Window\\\"]}\"}}]}";

    @Test
    void sendsBearerTokenAndParsesChatCompletionResponse() throws IOException {
        // Given
        AtomicReference<String> authHeader = new AtomicReference<>("");
        HttpServer server = startServer(authHeader);
        try {
            AiClientConfig cfg =
                    config("http://127.0.0.1:" + server.getAddress().getPort(), "oa-key");
            OpenAiCompatibleAiAdapter adapter =
                    new OpenAiCompatibleAiAdapter(cfg, new PromptSanitizer());

            // When
            AiGuidanceResult result = adapter.generateGuidance(samplePrompt());

            // Then
            assertThat(authHeader.get()).isEqualTo("Bearer oa-key");
            assertThat(result.guidanceMessage()).isEqualTo("Track window start");
            assertThat(result.suggestedConcepts()).containsExactly("Sliding Window");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void rejectsBlankBaseUrl() {
        // Given
        OpenAiCompatibleAiAdapter adapter =
                new OpenAiCompatibleAiAdapter(config("", "k"), new PromptSanitizer());

        // When / Then
        assertThatThrownBy(() -> adapter.generateGuidance(samplePrompt()))
                .isInstanceOf(AiProviderUnavailableException.class);
    }

    @Test
    void generatesReviewAndRoadmapWithoutApiKey() throws IOException {
        String reviewBody =
                "{\"choices\":[{\"message\":{\"content\":"
                        + "\"{\\\"summary\\\":\\\"Good\\\",\\\"complexityAssessment\\\":\\\"O(n)\\\"}\"}}]}";
        AtomicReference<String> auth = new AtomicReference<>("unset");
        HttpServer server = startCustomServer(200, reviewBody, auth);
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
            OpenAiCompatibleAiAdapter noKey =
                    new OpenAiCompatibleAiAdapter(config(url, ""), new PromptSanitizer());
            AiCodeReviewResult review = noKey.generateCodeReview(sampleReview());
            assertThat(review.summary()).isEqualTo("Good");
            assertThat(auth.get()).isNull();
            assertThat(noKey.generateRoadmapSummary(List.of(sampleRec()))).contains("Good");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void throwsUnavailableOnHttp500AndIoFailure() throws IOException {
        HttpServer errServer =
                startCustomServer(500, "{\"error\":\"boom\"}", new AtomicReference<>());
        try {
            String errUrl = "http://127.0.0.1:" + errServer.getAddress().getPort();
            OpenAiCompatibleAiAdapter failing =
                    new OpenAiCompatibleAiAdapter(config(errUrl, "k"), new PromptSanitizer());
            assertThatThrownBy(() -> failing.generateGuidance(samplePrompt()))
                    .isInstanceOf(AiProviderUnavailableException.class);
            OpenAiCompatibleAiAdapter down =
                    new OpenAiCompatibleAiAdapter(
                            config("http://127.0.0.1:19996", "k"), new PromptSanitizer());
            assertThatThrownBy(() -> down.generateGuidance(samplePrompt()))
                    .isInstanceOf(AiProviderUnavailableException.class);
        } finally {
            errServer.stop(0);
        }
    }

    private CodeReviewPromptContext sampleReview() {
        return new CodeReviewPromptContext(
                "T", SubmissionStatus.ACCEPTED, 1, 1, "class Solution {}", List.of());
    }

    private TopicRecommendation sampleRec() {
        return new TopicRecommendation(
                "arrays", "Arrays", "streak", List.of(), Difficulty.EASY, List.of());
    }

    private HttpServer startCustomServer(
            int status, String body, AtomicReference<String> authHeader) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(
                "/chat/completions",
                exchange -> {
                    authHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
                    byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                    exchange.sendResponseHeaders(status, bytes.length);
                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(bytes);
                    }
                });
        server.start();
        return server;
    }

    private AiClientConfig config(String baseUrl, String key) {
        return new AiClientConfig(
                AiProviderType.OPENAI_COMPATIBLE, baseUrl, key, "local-model", 2, 3);
    }

    private CoachPromptContext samplePrompt() {
        return new CoachPromptContext(
                "Burst", "Unique", List.of("Strings"), 2, CoachMode.GUIDED, "hi");
    }

    private HttpServer startServer(AtomicReference<String> authHeader) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(
                "/chat/completions",
                exchange -> {
                    authHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
                    byte[] bytes = OK_OPENAI_BODY.getBytes(StandardCharsets.UTF_8);
                    exchange.sendResponseHeaders(200, bytes.length);
                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(bytes);
                    }
                });
        server.start();
        return server;
    }
}
