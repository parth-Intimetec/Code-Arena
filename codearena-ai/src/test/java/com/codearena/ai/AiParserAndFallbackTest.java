package com.codearena.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.contracts.learning.AiProviderType;
import com.codearena.contracts.learning.CoachMode;
import com.codearena.contracts.problem.Difficulty;
import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.domain.exception.AiProviderUnavailableException;
import com.codearena.domain.learning.CoachPromptContext;
import com.codearena.domain.learning.CodeReviewPromptContext;
import com.codearena.domain.learning.TopicRecommendation;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class AiParserAndFallbackTest {

    private final AiJsonResponseParser parser =
            new AiJsonResponseParser(JsonMapper.builder().build());

    @Test
    void extractsNonObjectProseFallbackAndRejectsInvalidPayloads() {
        String prose = "Hint: {\"guidanceMessage\":\"Use BFS\",\"guidingQuestions\":[\" \"]} end";
        assertThat(parser.parseGuidance(prose).guidanceMessage()).isEqualTo("Use BFS");
        assertThat(parser.parseGuidance(prose).guidingQuestions()).isEmpty();
        assertThat(
                        parser.parseGuidance(
                                        "{\"guidanceMessage\":\"ok\",\"suggestedConcepts\":123}")
                                .suggestedConcepts())
                .isEmpty();

        assertThatThrownBy(() -> parser.parseGuidance("[1,2]"))
                .isInstanceOf(AiProviderUnavailableException.class);
        assertThatThrownBy(() -> parser.parseGuidance("not json"))
                .isInstanceOf(AiProviderUnavailableException.class);
        assertThatThrownBy(() -> parser.parseGuidance("{}"))
                .isInstanceOf(AiProviderUnavailableException.class);
        assertThatThrownBy(() -> parser.parseReview("{\"complexityAssessment\":\"O(n)\"}"))
                .isInstanceOf(AiProviderUnavailableException.class);
    }

    @Test
    void rejectsEmptyEnvelopesAndThoughtOnlyParts() {
        assertThatThrownBy(() -> parser.extractGeminiText("{bad"))
                .isInstanceOf(AiProviderUnavailableException.class);
        assertThatThrownBy(() -> parser.extractGeminiText("{\"candidates\":[{}]}"))
                .isInstanceOf(AiProviderUnavailableException.class);
        String onlyThought =
                "{\"candidates\":[{\"content\":{\"parts\":[{\"thought\":true,\"text\":\"hmm\"}]}}]}";
        assertThatThrownBy(() -> parser.extractGeminiText(onlyThought))
                .isInstanceOf(AiProviderUnavailableException.class);
        assertThatThrownBy(() -> parser.extractOpenAiText("{\"choices\":[{\"message\":{}}]}"))
                .isInstanceOf(AiProviderUnavailableException.class);
        assertThatThrownBy(() -> parser.extractOpenAiText("{bad"))
                .isInstanceOf(AiProviderUnavailableException.class);
    }

    @Test
    void coversLogSanitizerPromptSanitizerFallbackAndResilientNoneProvider() {
        assertThat(AiLogSanitizer.snippet(null)).isEmpty();
        assertThat(AiLogSanitizer.snippet("   ")).isEmpty();
        assertThat(AiLogSanitizer.snippet("a   b\nc")).isEqualTo("a b c");
        assertThat(AiLogSanitizer.snippet("x".repeat(350))).hasSize(303).endsWith("...");

        PromptSanitizer sanitizer = new PromptSanitizer();
        assertThat(sanitizer.buildGuidanceSystemPrompt(4)).contains("outline");
        assertThat(sanitizer.wrapUntrustedMessage(null)).contains("<untrusted_learner_message>");
        assertThat(sanitizer.buildReviewUserPrompt(sampleReview(List.of()))).contains("None");
        assertThat(sanitizer.buildReviewUserPrompt(sampleReview(List.of("L1")))).contains("L1");
        assertThat(sanitizer.buildRoadmapPrompt(List.of(sampleRec()))).contains("Arrays");
    }

    @Test
    void coversRuleBasedFallbackCoachAndResilientAdapterNoneProvider() {
        RuleBasedFallbackCoach fallback = new RuleBasedFallbackCoach();
        CoachPromptContext prompt =
                new CoachPromptContext("T", "D", List.of("Arrays"), 1, CoachMode.HINT, "");
        assertThatThrownBy(() -> fallback.generateGuidance(prompt))
                .isInstanceOf(AiProviderUnavailableException.class);
        assertThatThrownBy(() -> fallback.generateCodeReview(sampleReview(List.of())))
                .isInstanceOf(AiProviderUnavailableException.class);
        assertThatThrownBy(() -> fallback.generateRoadmapSummary(List.of(sampleRec())))
                .isInstanceOf(AiProviderUnavailableException.class);

        ResilientAiCoachAdapter adapter =
                new ResilientAiCoachAdapter(
                        fallback, AiProviderType.NONE, CircuitBreaker.ofDefaults("none-cb"), true);
        assertThat(adapter.activeProvider()).isEqualTo(AiProviderType.NONE);
        assertThat(adapter.isAiEnabled()).isFalse();
        assertThatThrownBy(() -> adapter.generateCodeReview(sampleReview(List.of())))
                .isInstanceOf(AiProviderUnavailableException.class);
        assertThatThrownBy(() -> adapter.generateRoadmapSummary(List.of(sampleRec())))
                .isInstanceOf(AiProviderUnavailableException.class);
    }

    private CodeReviewPromptContext sampleReview(List<String> findings) {
        return new CodeReviewPromptContext(
                "T", SubmissionStatus.ACCEPTED, 1, 1, "class Solution {}", findings);
    }

    private TopicRecommendation sampleRec() {
        return new TopicRecommendation(
                "arrays", "Arrays", "streak 2", List.of("prefix"), Difficulty.EASY, List.of());
    }
}
