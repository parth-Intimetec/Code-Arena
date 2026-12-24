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
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.json.JsonMapper;

public class GeminiAiAdapter implements AiCoachPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(GeminiAiAdapter.class);
    private static final int OK_MIN = 200;
    private static final int OK_MAX = 299;
    private static final int HTTP_UNAVAILABLE = 503;
    private static final int MAX_TRANSIENT_RETRIES = 2;
    private static final long RETRY_BACKOFF_MS = 1500L;
    private static final double DEFAULT_TEMPERATURE = 0.3;

    private final AiClientConfig config;
    private final HttpClient httpClient;
    private final JsonMapper jsonMapper;
    private final PromptSanitizer sanitizer;
    private final AiJsonResponseParser parser;

    public GeminiAiAdapter(AiClientConfig config, PromptSanitizer sanitizer) {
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
        String text = invokeGemini(systemPrompt, userPrompt, jsonGenerationConfig());
        return parseStructured(text, parser::parseGuidance);
    }

    @Override
    public AiCodeReviewResult generateCodeReview(CodeReviewPromptContext context) {
        String systemPrompt = sanitizer.buildReviewSystemPrompt();
        String userPrompt = sanitizer.buildReviewUserPrompt(context);
        String text = invokeGemini(systemPrompt, userPrompt, jsonGenerationConfig());
        return parseStructured(text, parser::parseReview);
    }

    @Override
    public String generateRoadmapSummary(List<TopicRecommendation> recommendations) {
        String systemPrompt =
                "You are CodeArena's learning advisor. Reply concisely with plain text only.";
        String userPrompt = sanitizer.buildRoadmapPrompt(recommendations);
        return invokeGemini(systemPrompt, userPrompt, textGenerationConfig()).trim();
    }

    private String invokeGemini(
            String systemPrompt, String userPrompt, Map<String, Object> generationConfig) {
        requireApiKey();
        String body = buildPayload(systemPrompt, userPrompt, generationConfig);
        HttpRequest request = buildRequest(body);
        HttpResponse<String> response = sendRequest(request);
        return extractText(response.body());
    }

    private HttpRequest buildRequest(String body) {
        URI endpoint =
                URI.create(
                        cleanBaseUrl() + "/v1beta/models/" + config.model() + ":generateContent");
        return HttpRequest.newBuilder(endpoint)
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", config.apiKey())
                .timeout(Duration.ofSeconds(config.requestTimeoutSeconds()))
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    private String extractText(String responseBody) {
        try {
            return parser.extractGeminiText(responseBody);
        } catch (AiProviderUnavailableException ex) {
            LOGGER.warn(
                    "Gemini API parse failure -> provider=GEMINI, reason={}, snippet={}",
                    AiLogSanitizer.snippet(ex.getMessage()),
                    AiLogSanitizer.snippet(responseBody));
            throw ex;
        }
    }

    private <T> T parseStructured(String rawText, Function<String, T> converter) {
        try {
            return converter.apply(rawText);
        } catch (AiProviderUnavailableException ex) {
            LOGGER.warn(
                    "Gemini API parse failure -> provider=GEMINI, reason={}, snippet={}",
                    AiLogSanitizer.snippet(ex.getMessage()),
                    AiLogSanitizer.snippet(rawText));
            throw ex;
        }
    }

    private Map<String, Object> jsonGenerationConfig() {
        return Map.of("responseMimeType", "application/json", "temperature", DEFAULT_TEMPERATURE);
    }

    private Map<String, Object> textGenerationConfig() {
        return Map.of("temperature", DEFAULT_TEMPERATURE);
    }

    private String buildPayload(
            String systemPrompt, String userPrompt, Map<String, Object> generationConfig) {
        Map<String, Object> payload =
                Map.of(
                        "system_instruction",
                        Map.of("parts", List.of(Map.of("text", systemPrompt))),
                        "contents",
                        List.of(
                                Map.of(
                                        "role",
                                        "user",
                                        "parts",
                                        List.of(Map.of("text", userPrompt)))),
                        "generationConfig",
                        generationConfig);
        return jsonMapper.writeValueAsString(payload);
    }

    private HttpResponse<String> sendRequest(HttpRequest request) {
        HttpResponse<String> response = sendOnce(request);
        int attempts = 0;
        while (response.statusCode() == HTTP_UNAVAILABLE && attempts < MAX_TRANSIENT_RETRIES) {
            attempts++;
            LOGGER.warn(
                    "Gemini API transient 503 -> provider=GEMINI, retry={}/{}",
                    attempts,
                    MAX_TRANSIENT_RETRIES);
            pauseBeforeRetry(RETRY_BACKOFF_MS * attempts);
            response = sendOnce(request);
        }
        ensureSuccess(response);
        return response;
    }

    private HttpResponse<String> sendOnce(HttpRequest request) {
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            LOGGER.warn("Gemini API interrupted -> provider=GEMINI");
            throw new AiProviderUnavailableException("Gemini request was interrupted");
        } catch (IOException ex) {
            String reason = ex.getClass().getSimpleName() + ": " + ex.getMessage();
            LOGGER.warn(
                    "Gemini API I/O failure -> provider=GEMINI, reason={}",
                    AiLogSanitizer.snippet(reason));
            throw new AiProviderUnavailableException("Gemini request failed: " + ex.getMessage());
        }
    }

    private void pauseBeforeRetry(long delayMs) {
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiProviderUnavailableException("Gemini retry wait was interrupted");
        }
    }

    private void ensureSuccess(HttpResponse<String> response) {
        if (response.statusCode() < OK_MIN || response.statusCode() > OK_MAX) {
            LOGGER.warn(
                    "Gemini API non-2xx -> provider=GEMINI, status={}, body={}",
                    response.statusCode(),
                    AiLogSanitizer.snippet(response.body()));
            throw new AiProviderUnavailableException(
                    "Gemini returned HTTP status " + response.statusCode());
        }
    }

    private void requireApiKey() {
        if (config.apiKey() == null || config.apiKey().isBlank()) {
            throw new AiProviderUnavailableException("Gemini API key is not configured");
        }
    }

    private String cleanBaseUrl() {
        return config.baseUrl().endsWith("/")
                ? config.baseUrl().substring(0, config.baseUrl().length() - 1)
                : config.baseUrl();
    }
}
