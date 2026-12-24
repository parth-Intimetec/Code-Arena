package com.codearena.backend.web;

import com.codearena.contracts.ApiRoutes;
import com.codearena.contracts.problem.CreateProblemRequest;
import com.codearena.contracts.problem.CreateTestCaseRequest;
import com.codearena.contracts.problem.CreateTopicRequest;
import com.codearena.contracts.problem.HintAuthorResponse;
import com.codearena.contracts.problem.ProblemSummaryResponse;
import com.codearena.contracts.problem.TestCaseAuthorResponse;
import com.codearena.contracts.problem.TopicResponse;
import com.codearena.contracts.problem.UpdateProblemRequest;
import com.codearena.contracts.problem.UpsertHintRequest;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.problem.CreateTopicCommand;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.problem.ProblemAuthoringService;
import com.codearena.domain.problem.TestCase;
import com.codearena.domain.problem.Topic;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasAnyRole('PROBLEM_AUTHOR', 'ADMIN')")
public class ProblemAuthoringController {

    private final ProblemAuthoringService authoringService;

    public ProblemAuthoringController(ProblemAuthoringService authoringService) {
        this.authoringService = authoringService;
    }

    @PostMapping(ApiRoutes.AUTHOR_TOPICS)
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public TopicResponse createTopic(
            @Valid @RequestBody CreateTopicRequest request,
            @AuthenticationPrincipal AuthenticatedActor actor,
            HttpServletRequest httpRequest) {
        CreateTopicCommand command =
                new CreateTopicCommand(request.code(), request.name(), request.description());
        Topic created = authoringService.createTopic(command, actor, contextOf(httpRequest));
        return ProblemDtoMapper.toTopicResponse(created);
    }

    @PostMapping(ApiRoutes.AUTHOR_PROBLEMS)
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public ProblemSummaryResponse createProblem(
            @Valid @RequestBody CreateProblemRequest request,
            @AuthenticationPrincipal AuthenticatedActor actor,
            HttpServletRequest httpRequest) {
        Problem created =
                authoringService.createProblem(
                        ProblemDtoMapper.toCreateProblemCommand(request),
                        actor,
                        contextOf(httpRequest));
        return ProblemDtoMapper.toProblemSummary(created);
    }

    @PutMapping(ApiRoutes.AUTHOR_PROBLEMS + "/{problemId}")
    @Transactional
    public ProblemSummaryResponse updateProblem(
            @PathVariable long problemId,
            @Valid @RequestBody UpdateProblemRequest request,
            @AuthenticationPrincipal AuthenticatedActor actor,
            HttpServletRequest httpRequest) {
        Problem updated =
                authoringService.updateProblem(
                        problemId,
                        ProblemDtoMapper.toUpdateProblemCommand(request),
                        actor,
                        contextOf(httpRequest));
        return ProblemDtoMapper.toProblemSummary(updated);
    }

    @PatchMapping(ApiRoutes.AUTHOR_PROBLEMS + "/{problemId}/deactivate")
    @Transactional
    public ProblemSummaryResponse deactivateProblem(
            @PathVariable long problemId,
            @AuthenticationPrincipal AuthenticatedActor actor,
            HttpServletRequest httpRequest) {
        Problem updated =
                authoringService.deactivateProblem(problemId, actor, contextOf(httpRequest));
        return ProblemDtoMapper.toProblemSummary(updated);
    }

    @PatchMapping(ApiRoutes.AUTHOR_PROBLEMS + "/{problemId}/activate")
    @Transactional
    public ProblemSummaryResponse activateProblem(
            @PathVariable long problemId,
            @AuthenticationPrincipal AuthenticatedActor actor,
            HttpServletRequest httpRequest) {
        Problem updated =
                authoringService.activateProblem(problemId, actor, contextOf(httpRequest));
        return ProblemDtoMapper.toProblemSummary(updated);
    }

    @GetMapping(ApiRoutes.AUTHOR_PROBLEMS + "/{problemId}/test-cases")
    public List<TestCaseAuthorResponse> listTestCases(
            @PathVariable long problemId, @AuthenticationPrincipal AuthenticatedActor actor) {
        return authoringService.listAllTestCases(problemId, actor).stream()
                .map(ProblemDtoMapper::toTestCaseAuthor)
                .toList();
    }

    @PostMapping(ApiRoutes.AUTHOR_PROBLEMS + "/{problemId}/test-cases")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public TestCaseAuthorResponse addTestCase(
            @PathVariable long problemId,
            @Valid @RequestBody CreateTestCaseRequest request,
            @AuthenticationPrincipal AuthenticatedActor actor,
            HttpServletRequest httpRequest) {
        TestCase created =
                authoringService.addTestCase(
                        ProblemDtoMapper.toCreateTestCaseCommand(problemId, request),
                        actor,
                        contextOf(httpRequest));
        return ProblemDtoMapper.toTestCaseAuthor(created);
    }

    @GetMapping(ApiRoutes.AUTHOR_PROBLEMS + "/{problemId}/hints")
    public List<HintAuthorResponse> listHints(
            @PathVariable long problemId, @AuthenticationPrincipal AuthenticatedActor actor) {
        return authoringService.listHints(problemId, actor).stream()
                .map(ProblemDtoMapper::toHintAuthor)
                .toList();
    }

    @PutMapping(ApiRoutes.AUTHOR_PROBLEMS + "/{problemId}/hints")
    @Transactional
    public List<HintAuthorResponse> upsertHints(
            @PathVariable long problemId,
            @RequestBody List<@Valid UpsertHintRequest> requests,
            @AuthenticationPrincipal AuthenticatedActor actor,
            HttpServletRequest httpRequest) {
        return authoringService
                .upsertHints(
                        problemId,
                        ProblemDtoMapper.toUpsertHintCommands(requests),
                        actor,
                        contextOf(httpRequest))
                .stream()
                .map(ProblemDtoMapper::toHintAuthor)
                .toList();
    }

    private RequestContext contextOf(HttpServletRequest request) {
        return new RequestContext(request.getRemoteAddr());
    }
}
