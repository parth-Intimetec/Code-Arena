package com.codearena.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.contracts.learning.AiProviderType;
import com.codearena.contracts.learning.CoachMode;
import com.codearena.domain.exception.AiProviderUnavailableException;
import com.codearena.domain.learning.AiCodeReviewResult;
import com.codearena.domain.learning.AiGuidanceResult;
import com.codearena.domain.learning.CoachPromptContext;
import com.codearena.domain.learning.CodeReviewPromptContext;
import com.codearena.domain.learning.TopicRecommendation;
import com.codearena.domain.port.AiCoachPort;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ResilientAiCoachAdapterTest {

    @Test
    void opensCircuitBreakerAfterConsecutiveFailuresAndShortCircuitsDelegate() {
        // Given
        AtomicInteger calls = new AtomicInteger(0);
        AiCoachPort failing = failingCoach(calls);
        CircuitBreaker breaker =
                CircuitBreaker.of(
                        "test-ai",
                        CircuitBreakerConfig.custom()
                                .slidingWindowSize(3)
                                .minimumNumberOfCalls(3)
                                .failureRateThreshold(50)
                                .waitDurationInOpenState(Duration.ofSeconds(30))
                                .recordExceptions(AiProviderUnavailableException.class)
                                .build());
        ResilientAiCoachAdapter adapter =
                new ResilientAiCoachAdapter(failing, AiProviderType.GEMINI, breaker, true);
        CoachPromptContext prompt =
                new CoachPromptContext("T", "D", List.of("Arrays"), 1, CoachMode.HINT, "");

        // When
        for (int i = 0; i < 4; i++) {
            assertThatThrownBy(() -> adapter.generateGuidance(prompt))
                    .isInstanceOf(AiProviderUnavailableException.class);
        }

        // Then
        assertThat(adapter.circuitBreakerState()).isEqualTo("OPEN");
        assertThat(calls.get()).isEqualTo(3);
    }

    @Test
    void respectsKillSwitchToggle() {
        // Given
        CircuitBreaker breaker = CircuitBreaker.ofDefaults("kill-switch-test");
        ResilientAiCoachAdapter adapter =
                new ResilientAiCoachAdapter(
                        new RuleBasedFallbackCoach(), AiProviderType.GEMINI, breaker, true);

        // When
        adapter.setAiEnabled(false);

        // Then
        assertThat(adapter.isAiEnabled()).isFalse();
        assertThatThrownBy(() ->
                        adapter.generateGuidance(
                                new CoachPromptContext("T", "D", List.of(), 1, CoachMode.HINT, "")))
                .isInstanceOf(AiProviderUnavailableException.class);
    }

    private AiCoachPort failingCoach(AtomicInteger calls) {
        return new AiCoachPort() {
            @Override
            public AiGuidanceResult generateGuidance(CoachPromptContext context) {
                calls.incrementAndGet();
                throw new AiProviderUnavailableException("429");
            }

            @Override
            public AiCodeReviewResult generateCodeReview(CodeReviewPromptContext context) {
                throw new AiProviderUnavailableException("429");
            }

            @Override
            public String generateRoadmapSummary(List<TopicRecommendation> recommendations) {
                throw new AiProviderUnavailableException("429");
            }
        };
    }
}
