package com.codearena.domain.port;

import com.codearena.domain.learning.AiCodeReviewResult;
import com.codearena.domain.learning.AiGuidanceResult;
import com.codearena.domain.learning.CoachPromptContext;
import com.codearena.domain.learning.CodeReviewPromptContext;
import com.codearena.domain.learning.TopicRecommendation;
import java.util.List;

public interface AiCoachPort {

    AiGuidanceResult generateGuidance(CoachPromptContext context);

    AiCodeReviewResult generateCodeReview(CodeReviewPromptContext context);

    String generateRoadmapSummary(List<TopicRecommendation> recommendations);
}
