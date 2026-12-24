package com.codearena.ai;

import com.codearena.domain.exception.AiProviderUnavailableException;
import com.codearena.domain.learning.AiCodeReviewResult;
import com.codearena.domain.learning.AiGuidanceResult;
import com.codearena.domain.learning.CoachPromptContext;
import com.codearena.domain.learning.CodeReviewPromptContext;
import com.codearena.domain.learning.TopicRecommendation;
import com.codearena.domain.port.AiCoachPort;
import java.util.List;

public class RuleBasedFallbackCoach implements AiCoachPort {

    private static final String MSG =
            "External AI provider is disabled; using deterministic fallback.";

    @Override
    public AiGuidanceResult generateGuidance(CoachPromptContext context) {
        throw new AiProviderUnavailableException(MSG);
    }

    @Override
    public AiCodeReviewResult generateCodeReview(CodeReviewPromptContext context) {
        throw new AiProviderUnavailableException(MSG);
    }

    @Override
    public String generateRoadmapSummary(List<TopicRecommendation> recommendations) {
        throw new AiProviderUnavailableException(MSG);
    }
}
