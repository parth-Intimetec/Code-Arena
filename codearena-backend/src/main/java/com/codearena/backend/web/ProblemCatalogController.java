package com.codearena.backend.web;

import com.codearena.contracts.ApiRoutes;
import com.codearena.contracts.common.PageResponse;
import com.codearena.contracts.problem.ProblemDetailResponse;
import com.codearena.contracts.problem.ProblemSummaryResponse;
import com.codearena.contracts.problem.StarterFileResponse;
import com.codearena.contracts.problem.TopicResponse;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.problem.ProblemCatalogService;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasAnyRole('LEARNER', 'PROBLEM_AUTHOR', 'ADMIN')")
public class ProblemCatalogController {

    private final ProblemCatalogService catalogService;

    public ProblemCatalogController(ProblemCatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping(ApiRoutes.TOPICS)
    public List<TopicResponse> listTopics() {
        return catalogService.listTopics().stream().map(ProblemDtoMapper::toTopicResponse).toList();
    }

    @GetMapping(ApiRoutes.PROBLEMS)
    public PageResponse<ProblemSummaryResponse> browseProblems(ProblemSearchParams query) {
        PageSlice<Problem> slice =
                catalogService.browseActiveProblems(query.toFilter(), query.toPageRequest());
        return IdentityDtoMapper.toPageResponse(slice, ProblemDtoMapper::toProblemSummary);
    }

    @GetMapping(ApiRoutes.PROBLEMS_RANDOM)
    public ProblemDetailResponse randomProblem(ProblemSearchParams query) {
        return ProblemDtoMapper.toProblemDetail(
                catalogService.getRandomActiveProblem(query.toFilter()));
    }

    @GetMapping(ApiRoutes.PROBLEMS + "/{problemId}")
    public ProblemDetailResponse getProblemDetail(@PathVariable long problemId) {
        return ProblemDtoMapper.toProblemDetail(catalogService.getActiveProblemDetail(problemId));
    }

    @GetMapping(ApiRoutes.PROBLEMS + "/{problemId}/starter")
    public StarterFileResponse getStarterFile(@PathVariable long problemId) {
        return ProblemDtoMapper.toStarterFileResponse(catalogService.getStarterFile(problemId));
    }
}
