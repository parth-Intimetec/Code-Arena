package com.codearena.ai;

import com.codearena.domain.exception.AiProviderUnavailableException;
import com.codearena.domain.learning.AiCodeReviewResult;
import com.codearena.domain.learning.AiGuidanceResult;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class AiJsonResponseParser {

    private final JsonMapper jsonMapper;

    AiJsonResponseParser(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    AiGuidanceResult parseGuidance(String rawText) {
        JsonNode node = parseJsonObject(rawText);
        String message = requireText(node, "guidanceMessage");
        return new AiGuidanceResult(
                message,
                readStringList(node, "guidingQuestions"),
                readStringList(node, "suggestedConcepts"));
    }

    AiCodeReviewResult parseReview(String rawText) {
        JsonNode node = parseJsonObject(rawText);
        String summary = requireText(node, "summary");
        String complexity = optionalText(node, "complexityAssessment", "Complexity not specified.");
        return new AiCodeReviewResult(
                summary, complexity, readStringList(node, "improvementSuggestions"));
    }

    String extractGeminiText(String responseBody) {
        JsonNode root = readEnvelope(responseBody, "Gemini");
        JsonNode parts = root.path("candidates").path(0).path("content").path("parts");
        if (!parts.isArray() || parts.isEmpty()) {
            throw new AiProviderUnavailableException("Gemini returned no content parts");
        }
        String combined = collectNonThoughtText(parts);
        if (combined.isBlank()) {
            throw new AiProviderUnavailableException(
                    "Gemini returned an empty non-thought response");
        }
        return combined;
    }

    String extractOpenAiText(String responseBody) {
        JsonNode root = readEnvelope(responseBody, "OpenAI-compatible");
        JsonNode textNode = root.path("choices").path(0).path("message").path("content");
        if (!textNode.isString() || textNode.asString().isBlank()) {
            throw new AiProviderUnavailableException("OpenAI-compatible API returned empty text");
        }
        return textNode.asString();
    }

    private JsonNode readEnvelope(String responseBody, String providerLabel) {
        try {
            return jsonMapper.readTree(responseBody);
        } catch (RuntimeException ex) {
            throw new AiProviderUnavailableException(
                    "Failed to parse "
                            + providerLabel
                            + " API envelope: "
                            + AiLogSanitizer.snippet(ex.getMessage()));
        }
    }

    private String collectNonThoughtText(JsonNode parts) {
        List<String> texts = new ArrayList<>();
        for (JsonNode part : parts) {
            if (isThoughtPart(part)) {
                continue;
            }
            JsonNode textNode = part.path("text");
            if (textNode.isString() && !textNode.asString().isBlank()) {
                texts.add(textNode.asString());
            }
        }
        return String.join("\n", texts);
    }

    private boolean isThoughtPart(JsonNode part) {
        JsonNode thought = part.path("thought");
        return thought.isBoolean() && thought.booleanValue();
    }

    private JsonNode parseJsonObject(String rawText) {
        String candidate = extractJsonObjectText(rawText);
        try {
            JsonNode node = jsonMapper.readTree(candidate);
            if (!node.isObject()) {
                throw new AiProviderUnavailableException("AI response was not a valid JSON object");
            }
            return node;
        } catch (AiProviderUnavailableException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new AiProviderUnavailableException(
                    "AI response was not valid JSON: " + AiLogSanitizer.snippet(ex.getMessage()));
        }
    }

    private String extractJsonObjectText(String rawText) {
        String unfenced = stripCodeFence(rawText).trim();
        if (unfenced.startsWith("{") && unfenced.endsWith("}")) {
            return unfenced;
        }
        int firstBrace = unfenced.indexOf('{');
        int lastBrace = unfenced.lastIndexOf('}');
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            return unfenced.substring(firstBrace, lastBrace + 1).trim();
        }
        return unfenced;
    }

    private String stripCodeFence(String rawText) {
        String trimmed = rawText.trim();
        int openFence = trimmed.indexOf("```");
        if (openFence < 0) {
            return trimmed;
        }
        int firstNewline = trimmed.indexOf('\n', openFence);
        int closeFence = trimmed.indexOf("```", Math.max(firstNewline, openFence + 3));
        if (firstNewline > openFence && closeFence > firstNewline) {
            return trimmed.substring(firstNewline + 1, closeFence).trim();
        }
        return trimmed;
    }

    private String requireText(JsonNode node, String field) {
        JsonNode child = node.path(field);
        if (!child.isString() || child.asString().isBlank()) {
            throw new AiProviderUnavailableException("AI JSON missing required field: " + field);
        }
        return child.asString();
    }

    private String optionalText(JsonNode node, String field, String fallback) {
        JsonNode child = node.path(field);
        if (child.isString() && !child.asString().isBlank()) {
            return child.asString();
        }
        return fallback;
    }

    private List<String> readStringList(JsonNode node, String field) {
        JsonNode array = node.path(field);
        if (!array.isArray()) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        for (JsonNode item : array) {
            if (item.isString() && !item.asString().isBlank()) {
                values.add(item.asString());
            }
        }
        return List.copyOf(values);
    }
}
