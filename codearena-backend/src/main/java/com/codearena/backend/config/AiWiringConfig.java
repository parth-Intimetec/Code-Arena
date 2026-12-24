package com.codearena.backend.config;

import com.codearena.ai.AiClientConfig;
import com.codearena.ai.GeminiAiAdapter;
import com.codearena.ai.OpenAiCompatibleAiAdapter;
import com.codearena.ai.PromptSanitizer;
import com.codearena.ai.ResilientAiCoachAdapter;
import com.codearena.ai.RuleBasedFallbackCoach;
import com.codearena.contracts.learning.AiProviderType;
import com.codearena.domain.exception.AiProviderUnavailableException;
import com.codearena.domain.port.AiCoachPort;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import java.time.Duration;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiWiringConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger(AiWiringConfig.class);

    @Bean
    PromptSanitizer promptSanitizer() {
        return new PromptSanitizer();
    }

    @Bean
    CircuitBreaker aiCircuitBreaker(AiProperties properties) {
        CircuitBreakerConfig config =
                CircuitBreakerConfig.custom()
                        .failureRateThreshold(properties.failureRateThreshold())
                        .minimumNumberOfCalls(properties.minimumNumberOfCalls())
                        .slidingWindowSize(Math.max(properties.minimumNumberOfCalls(), 6))
                        .waitDurationInOpenState(
                                Duration.ofSeconds(properties.waitDurationOpenSeconds()))
                        .recordExceptions(AiProviderUnavailableException.class)
                        .build();
        return CircuitBreaker.of("codearena-ai-coach", config);
    }

    @Bean
    ResilientAiCoachAdapter resilientAiCoachAdapter(
            AiProperties properties, PromptSanitizer sanitizer, CircuitBreaker circuitBreaker) {
        AiProviderType providerType = resolveProviderType(properties.provider());
        AiCoachPort delegate = createDelegate(providerType, properties, sanitizer);
        return new ResilientAiCoachAdapter(
                delegate, providerType, circuitBreaker, properties.enabled());
    }

    @Bean
    ApplicationRunner aiCoachStartupLogger(
            AiProperties properties, ResilientAiCoachAdapter adapter) {
        return args ->
                LOGGER.info(
                        describeStartupStatus(
                                properties, adapter.activeProvider(), adapter.isAiEnabled()));
    }

    String describeStartupStatus(
            AiProperties properties, AiProviderType provider, boolean enabled) {
        if (provider == AiProviderType.NONE) {
            return "CodeArena AI Coach ready -> provider=none, mode=FALLBACK_DETERMINISTIC";
        }
        String providerLabel = provider.name().toLowerCase(Locale.ROOT);
        if (!enabled) {
            return "CodeArena AI Coach ready -> provider="
                    + providerLabel
                    + ", mode=FALLBACK_DETERMINISTIC (AI disabled)";
        }
        return switch (provider) {
            case GEMINI -> describeGeminiStatus(properties.gemini());
            case OPENAI_COMPATIBLE -> describeOpenAiStatus(properties.openai());
            case NONE -> "CodeArena AI Coach ready -> provider=none, mode=FALLBACK_DETERMINISTIC";
        };
    }

    private String describeGeminiStatus(AiProperties.GeminiSettings gemini) {
        if (gemini != null && !isBlank(gemini.apiKey())) {
            return "CodeArena AI Coach ready -> provider=gemini, model="
                    + safeModel(gemini.model())
                    + ", mode=LIVE";
        }
        return "CodeArena AI Coach ready -> provider=gemini, mode=FALLBACK_DETERMINISTIC"
                + " (set GEMINI_API_KEY in .env to enable live AI)";
    }

    private String describeOpenAiStatus(AiProperties.OpenAiSettings openai) {
        if (openai != null && !isBlank(openai.baseUrl()) && !isBlank(openai.apiKey())) {
            return "CodeArena AI Coach ready -> provider=openai_compatible, model="
                    + safeModel(openai.model())
                    + ", mode=LIVE";
        }
        return "CodeArena AI Coach ready -> provider=openai_compatible,"
                + " mode=FALLBACK_DETERMINISTIC"
                + " (set OPENAI_COMPAT_BASE_URL and OPENAI_COMPAT_API_KEY in .env"
                + " to enable live AI)";
    }

    private String safeModel(String model) {
        return isBlank(model) ? "default" : model.trim();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private AiProviderType resolveProviderType(String rawProvider) {
        if (rawProvider == null || rawProvider.isBlank()) {
            return AiProviderType.NONE;
        }
        String normalized = rawProvider.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        return switch (normalized) {
            case "GEMINI" -> AiProviderType.GEMINI;
            case "OPENAI_COMPATIBLE", "OPENAI" -> AiProviderType.OPENAI_COMPATIBLE;
            default -> AiProviderType.NONE;
        };
    }

    private AiCoachPort createDelegate(
            AiProviderType providerType, AiProperties props, PromptSanitizer sanitizer) {
        return switch (providerType) {
            case GEMINI ->
                    new GeminiAiAdapter(
                            new AiClientConfig(
                                    providerType,
                                    props.gemini().baseUrl(),
                                    props.gemini().apiKey(),
                                    props.gemini().model(),
                                    props.connectTimeoutSeconds(),
                                    props.requestTimeoutSeconds()),
                            sanitizer);
            case OPENAI_COMPATIBLE ->
                    new OpenAiCompatibleAiAdapter(
                            new AiClientConfig(
                                    providerType,
                                    props.openai().baseUrl(),
                                    props.openai().apiKey(),
                                    props.openai().model(),
                                    props.connectTimeoutSeconds(),
                                    props.requestTimeoutSeconds()),
                            sanitizer);
            case NONE -> new RuleBasedFallbackCoach();
        };
    }
}
