package com.codearena.ai;

import com.codearena.contracts.learning.AiProviderType;
import com.codearena.domain.exception.AiProviderUnavailableException;
import com.codearena.domain.learning.AiCodeReviewResult;
import com.codearena.domain.learning.AiGuidanceResult;
import com.codearena.domain.learning.CoachPromptContext;
import com.codearena.domain.learning.CodeReviewPromptContext;
import com.codearena.domain.learning.TopicRecommendation;
import com.codearena.domain.port.AiCoachPort;
import com.codearena.domain.port.AiRuntimeControlPort;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ResilientAiCoachAdapter implements AiCoachPort, AiRuntimeControlPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(ResilientAiCoachAdapter.class);

    private final AiCoachPort delegate;
    private final AiProviderType providerType;
    private final CircuitBreaker circuitBreaker;
    private final AtomicBoolean enabled;

    public ResilientAiCoachAdapter(
            AiCoachPort delegate,
            AiProviderType providerType,
            CircuitBreaker circuitBreaker,
            boolean initiallyEnabled) {
        this.delegate = delegate;
        this.providerType = providerType;
        this.circuitBreaker = circuitBreaker;
        this.enabled = new AtomicBoolean(initiallyEnabled);
    }

    @Override
    public AiGuidanceResult generateGuidance(CoachPromptContext context) {
        return callWithBreaker(() -> delegate.generateGuidance(context));
    }

    @Override
    public AiCodeReviewResult generateCodeReview(CodeReviewPromptContext context) {
        return callWithBreaker(() -> delegate.generateCodeReview(context));
    }

    @Override
    public String generateRoadmapSummary(List<TopicRecommendation> recommendations) {
        return callWithBreaker(() -> delegate.generateRoadmapSummary(recommendations));
    }

    @Override
    public boolean isAiEnabled() {
        return enabled.get() && providerType != AiProviderType.NONE;
    }

    @Override
    public void setAiEnabled(boolean nextEnabled) {
        enabled.set(nextEnabled);
    }

    @Override
    public AiProviderType activeProvider() {
        return providerType;
    }

    @Override
    public String circuitBreakerState() {
        return circuitBreaker.getState().name();
    }

    private <T> T callWithBreaker(Supplier<T> supplier) {
        if (!isAiEnabled()) {
            throw new AiProviderUnavailableException("AI coach is disabled");
        }
        try {
            return circuitBreaker.executeSupplier(supplier);
        } catch (CallNotPermittedException ex) {
            LOGGER.warn(
                    "AI coach fallback -> provider={}, breakerState=OPEN,"
                            + " reason=circuit breaker open",
                    providerType);
            throw new AiProviderUnavailableException(
                    "AI circuit breaker is OPEN; falling back to deterministic hints");
        } catch (AiProviderUnavailableException ex) {
            LOGGER.warn(
                    "AI coach fallback -> provider={}, breakerState={}, reason={}",
                    providerType,
                    circuitBreaker.getState(),
                    AiLogSanitizer.snippet(ex.getMessage()));
            throw ex;
        }
    }
}
