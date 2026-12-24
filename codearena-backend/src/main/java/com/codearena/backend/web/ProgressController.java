package com.codearena.backend.web;

import com.codearena.contracts.ApiRoutes;
import com.codearena.contracts.learning.UserProgressResponse;
import com.codearena.contracts.learning.UserRecommendationsResponse;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.learning.LearningRecommendationService;
import com.codearena.domain.learning.ProgressAndRatingService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ProgressController {

    private final ProgressAndRatingService progressService;
    private final LearningRecommendationService recommendationService;

    public ProgressController(
            ProgressAndRatingService progressService,
            LearningRecommendationService recommendationService) {
        this.progressService = progressService;
        this.recommendationService = recommendationService;
    }

    @GetMapping(ApiRoutes.USERS_ME_PROGRESS)
    @PreAuthorize("hasAnyRole('LEARNER', 'PROBLEM_AUTHOR', 'ADMIN')")
    public UserProgressResponse getOwnProgress(@AuthenticationPrincipal AuthenticatedActor actor) {
        return LearningDtoMapper.toProgressResponse(
                progressService.getUserProgress(actor, actor.userId()));
    }

    @GetMapping(ApiRoutes.USERS_ME_RECOMMENDATIONS)
    @PreAuthorize("hasAnyRole('LEARNER', 'PROBLEM_AUTHOR', 'ADMIN')")
    public UserRecommendationsResponse getOwnRecommendations(
            @AuthenticationPrincipal AuthenticatedActor actor) {
        return LearningDtoMapper.toRecommendationsResponse(
                recommendationService.getRecommendations(actor, actor.userId()));
    }

    @GetMapping(ApiRoutes.ADMIN_USERS + "/{userId}/progress")
    @PreAuthorize("hasRole('ADMIN')")
    public UserProgressResponse getUserProgressForAdmin(
            @PathVariable long userId, @AuthenticationPrincipal AuthenticatedActor actor) {
        return LearningDtoMapper.toProgressResponse(progressService.getUserProgress(actor, userId));
    }

    @GetMapping(ApiRoutes.ADMIN_USERS + "/{userId}/recommendations")
    @PreAuthorize("hasRole('ADMIN')")
    public UserRecommendationsResponse getUserRecommendationsForAdmin(
            @PathVariable long userId, @AuthenticationPrincipal AuthenticatedActor actor) {
        return LearningDtoMapper.toRecommendationsResponse(
                recommendationService.getRecommendations(actor, userId));
    }
}
