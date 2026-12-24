package com.codearena.backend.web;

import com.codearena.contracts.ApiRoutes;
import com.codearena.contracts.learning.CoachGuidanceResponse;
import com.codearena.contracts.learning.CoachRequest;
import com.codearena.contracts.learning.NextHintRequest;
import com.codearena.contracts.learning.SubmissionAiReviewResponse;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.learning.CoachCommand;
import com.codearena.domain.learning.NextHintCommand;
import com.codearena.domain.learning.ProblemCoachService;
import jakarta.validation.Valid;
import java.util.Optional;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasAnyRole('LEARNER', 'PROBLEM_AUTHOR', 'ADMIN')")
public class CoachController {

    private final ProblemCoachService coachService;

    public CoachController(ProblemCoachService coachService) {
        this.coachService = coachService;
    }

    @PostMapping(ApiRoutes.PROBLEMS + "/{problemId}/coach")
    public CoachGuidanceResponse coachProblem(
            @PathVariable long problemId,
            @Valid @RequestBody CoachRequest request,
            @AuthenticationPrincipal AuthenticatedActor actor) {
        CoachCommand command =
                new CoachCommand(
                        request.mode(),
                        Optional.ofNullable(request.userMessage()),
                        Optional.ofNullable(request.hintLevel()));
        return LearningDtoMapper.toGuidanceResponse(
                coachService.coachProblem(problemId, command, actor));
    }

    @PostMapping(ApiRoutes.PROBLEMS + "/{problemId}/hints")
    public CoachGuidanceResponse requestNextHint(
            @PathVariable long problemId,
            @Valid @RequestBody NextHintRequest request,
            @AuthenticationPrincipal AuthenticatedActor actor) {
        NextHintCommand command =
                new NextHintCommand(
                        request.currentHintLevel(),
                        Optional.ofNullable(request.userAttemptSummary()));
        return LearningDtoMapper.toGuidanceResponse(
                coachService.requestNextHint(problemId, command, actor));
    }

    @PostMapping(ApiRoutes.SUBMISSIONS + "/{submissionId}/ai-review")
    public SubmissionAiReviewResponse reviewSubmission(
            @PathVariable long submissionId, @AuthenticationPrincipal AuthenticatedActor actor) {
        return LearningDtoMapper.toReviewResponse(
                coachService.reviewSubmission(submissionId, actor));
    }
}
