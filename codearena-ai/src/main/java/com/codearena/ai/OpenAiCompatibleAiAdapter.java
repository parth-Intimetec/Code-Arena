package com.codearena.ai;

import com.codearena.domain.exception.AiProviderUnavailableException;
import com.codearena.domain.learning.AiCodeReviewResult;
import com.codearena.domain.learning.AiGuidanceResult;
import com.codearena.domain.learning.CoachPromptContext;
import com.codearena.domain.learning.CodeReviewPromptContext;
import com.codearena.domain.learning.TopicRecommendation;
import com.codearena.domain.port.AiCoachPort;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.json.JsonMapper;

public class OpenAiCompatibleAiAdapter implements AiCoachPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(OpenAiCompatibleAiAdapter.class);
    private static final int OK_MIN = 200;
    private static final int OK_MAX = 299;

    private final AiClientConfig config;
    private final HttpClient httpClient;
    private final JsonMapper jsonMapper;
    private final PromptSanitizer sanitizer;
    private final AiJsonResponseParser parser;

    public OpenAiCompatibleAiAdapter(AiClientConfig config, PromptSanitizer sanitizer) {
        this.config = config;
        this.sanitizer = sanitizer;
        this.jsonMapper = JsonMapper.builder().build();
        this.parser = new AiJsonResponseParser(jsonMapper);
        this.httpClient =
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(config.connectTimeoutSeconds()))
                        .build();
    }

    @Override
    public AiGuidanceResult generateGuidance(CoachPromptContext context) {
        String systemPrompt = sanitizer.buildGuidanceSystemPrompt(context.hintLevel());
        String userPrompt = sanitizer.buildGuidanceUserPrompt(context);
        return parser.parseGuidance(invokeChat(systemPrompt, userPrompt));
    }

    @Override
    public AiCodeReviewResult generateCodeReview(CodeReviewPromptContext context) {
        String systemPrompt = sanitizer.buildReviewSystemPrompt();
        String userPrompt = sanitizer.buildReviewUserPrompt(context);
        return parser.parseReview(invokeChat(systemPrompt, userPrompt));
    }

    @Override
    public String generateRoadmapSummary(List<TopicRecommendation> recommendations) {
        String systemPrompt =
                "You are CodeArena's learning advisor. Reply concisely with plain text only.";
        return invokeChat(systemPrompt, sanitizer.buildRoadmapPrompt(recommendations)).trim();
    }

    private String invokeChat(String systemPrompt, String userPrompt) {
        if (config.baseUrl() == null || config.baseUrl().isBlank()) {
            throw new AiProviderUnavailableException("OpenAI-compatible baseUrl is not configured");
        }
        String body = buildPayload(systemPrompt, userPrompt);
        URI endpoint = URI.create(cleanBaseUrl() + "/chat/completions");
        HttpRequest.Builder builder =
                HttpRequest.newBuilder(endpoint)
                        .header("Content-Type", "application/json")
                        .timeout(Duration.ofSeconds(config.requestTimeoutSeconds()))
                        .POST(HttpRequest.BodyPublishers.ofString(body));
        if (config.apiKey() != null && !config.apiKey().isBlank()) {
            builder.header("Authorization", "Bearer " + config.apiKey());
        }
        HttpResponse<String> response = sendRequest(builder.build());
        return parser.extractOpenAiText(response.body());
    }

    private String buildPayload(String systemPrompt, String userPrompt) {
        Map<String, Object> payload =
                Map.of(
                        "model",
                        config.model(),
                        "messages",
                        List.of(
                                Map.of("role", "system", "content", systemPrompt),
                                Map.of("role", "user", "content", userPrompt)));
        return jsonMapper.writeValueAsString(payload);
    }

    private HttpResponse<String> sendRequest(HttpRequest request) {
        try {
            HttpResponse<String> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            ensureSuccess(response);
            return response;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            LOGGER.warn("OpenAI-compatible API interrupted -> provider=OPENAI_COMPATIBLE");
            throw new AiProviderUnavailableException("AI request was interrupted");
        } catch (IOException ex) {
            String reason = ex.getClass().getSimpleName() + ": " + ex.getMessage();
            LOGGER.warn(
                    "OpenAI-compatible API I/O failure -> provider=OPENAI_COMPATIBLE, reason={}",
                    AiLogSanitizer.snippet(reason));
            throw new AiProviderUnavailableException("AI request failed: " + ex.getMessage());
        }
    }

    private void ensureSuccess(HttpResponse<String> response) {
        if (response.statusCode() < OK_MIN || response.statusCode() > OK_MAX) {
            LOGGER.warn(
                    "OpenAI-compatible API non-2xx -> provider=OPENAI_COMPATIBLE,"
                            + " status={}, body={}",
                    response.statusCode(),
                    AiLogSanitizer.snippet(response.body()));
            throw new AiProviderUnavailableException(
                    "OpenAI-compatible API returned HTTP " + response.statusCode());
        }
    }

    private String cleanBaseUrl() {
        return config.baseUrl().endsWith("/")
                ? config.baseUrl().substring(0, config.baseUrl().length() - 1)
                : config.baseUrl();
    }
}
