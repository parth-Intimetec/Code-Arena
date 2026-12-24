package com.codearena.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.codearena.contracts.learning.AiProviderType;
import org.junit.jupiter.api.Test;

class AiWiringConfigTest {

    private final AiWiringConfig config = new AiWiringConfig();

    @Test
    void describeStartupStatusReturnsFallbackWhenGeminiKeyMissing() {
        AiProperties properties =
                buildProperties(
                        "gemini",
                        true,
                        new AiProperties.GeminiSettings(
                                "https://generativelanguage.googleapis.com",
                                "",
                                "gemini-3.8-flash"),
                        new AiProperties.OpenAiSettings("", "", ""));

        String status = config.describeStartupStatus(properties, AiProviderType.GEMINI, true);

        assertThat(status)
                .isEqualTo(
                        "CodeArena AI Coach ready -> provider=gemini,"
                                + " mode=FALLBACK_DETERMINISTIC"
                                + " (set GEMINI_API_KEY in .env to enable live AI)");
    }

    @Test
    void describeStartupStatusReturnsLiveWithoutLeakingGeminiKey() {
        String secretKey = "super-secret-gemini-key-12345";
        AiProperties properties =
                buildProperties(
                        "gemini",
                        true,
                        new AiProperties.GeminiSettings(
                                "https://generativelanguage.googleapis.com",
                                secretKey,
                                "gemini-3.8-flash"),
                        new AiProperties.OpenAiSettings("", "", ""));

        String status = config.describeStartupStatus(properties, AiProviderType.GEMINI, true);

        assertThat(status)
                .isEqualTo(
                        "CodeArena AI Coach ready -> provider=gemini,"
                                + " model=gemini-3.8-flash, mode=LIVE")
                .doesNotContain(secretKey)
                .doesNotContain("super-secret");
    }

    @Test
    void describeStartupStatusReturnsLiveWithoutLeakingOpenAiKey() {
        String secretKey = "sk-secret-openai-compat-99999";
        AiProperties properties =
                buildProperties(
                        "openai_compatible",
                        true,
                        new AiProperties.GeminiSettings("", "", ""),
                        new AiProperties.OpenAiSettings(
                                "https://api.groq.com/openai/v1",
                                secretKey,
                                "llama-3.3-70b-versatile"));

        String status =
                config.describeStartupStatus(properties, AiProviderType.OPENAI_COMPATIBLE, true);

        assertThat(status)
                .isEqualTo(
                        "CodeArena AI Coach ready -> provider=openai_compatible,"
                                + " model=llama-3.3-70b-versatile, mode=LIVE")
                .doesNotContain(secretKey)
                .doesNotContain("sk-secret");
    }

    @Test
    void describeStartupStatusReturnsFallbackWhenOpenAiKeyMissing() {
        AiProperties properties =
                buildProperties(
                        "openai_compatible",
                        true,
                        new AiProperties.GeminiSettings("", "", ""),
                        new AiProperties.OpenAiSettings(
                                "https://api.groq.com/openai/v1", "", "llama-3.3-70b-versatile"));

        String status =
                config.describeStartupStatus(properties, AiProviderType.OPENAI_COMPATIBLE, true);

        assertThat(status)
                .isEqualTo(
                        "CodeArena AI Coach ready -> provider=openai_compatible,"
                                + " mode=FALLBACK_DETERMINISTIC"
                                + " (set OPENAI_COMPAT_BASE_URL and OPENAI_COMPAT_API_KEY in .env"
                                + " to enable live AI)");
    }

    @Test
    void describeStartupStatusReturnsFallbackWhenAiDisabled() {
        String secretKey = "super-secret-gemini-key-12345";
        AiProperties properties =
                buildProperties(
                        "gemini",
                        false,
                        new AiProperties.GeminiSettings(
                                "https://generativelanguage.googleapis.com",
                                secretKey,
                                "gemini-3.8-flash"),
                        new AiProperties.OpenAiSettings("", "", ""));

        String status = config.describeStartupStatus(properties, AiProviderType.GEMINI, false);

        assertThat(status)
                .isEqualTo(
                        "CodeArena AI Coach ready -> provider=gemini,"
                                + " mode=FALLBACK_DETERMINISTIC (AI disabled)")
                .doesNotContain(secretKey);
    }

    @Test
    void describeStartupStatusReturnsFallbackWhenProviderIsNone() {
        AiProperties properties =
                buildProperties(
                        "none",
                        true,
                        new AiProperties.GeminiSettings("", "", ""),
                        new AiProperties.OpenAiSettings("", "", ""));

        String status = config.describeStartupStatus(properties, AiProviderType.NONE, false);

        assertThat(status)
                .isEqualTo(
                        "CodeArena AI Coach ready -> provider=none, mode=FALLBACK_DETERMINISTIC");
    }

    private AiProperties buildProperties(
            String provider,
            boolean enabled,
            AiProperties.GeminiSettings gemini,
            AiProperties.OpenAiSettings openai) {
        return new AiProperties(provider, enabled, 5, 15, 50, 3, 30, gemini, openai);
    }
}
