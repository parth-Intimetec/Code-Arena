package com.codearena.domain.problem;

import com.codearena.contracts.problem.TestCaseVisibility;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.exception.ResourceNotFoundException;
import java.util.List;

public class ProblemCatalogService {

    private final ProblemCatalogDependencies deps;

    public ProblemCatalogService(ProblemCatalogDependencies deps) {
        this.deps = deps;
    }

    public List<Topic> listTopics() {
        return deps.topicRepository().findAllOrderByCode();
    }

    public PageSlice<Problem> browseActiveProblems(ProblemFilter filter, PageRequest pageRequest) {
        return deps.problemRepository().findAll(filter.asActiveOnly(), pageRequest);
    }

    public ProblemDetail getActiveProblemDetail(long problemId) {
        Problem problem = requireActiveProblem(problemId);
        List<TestCase> sampleTests =
                deps
                        .testCaseRepository()
                        .findActiveByProblemIdAndVisibility(problemId, TestCaseVisibility.SAMPLE)
                        .stream()
                        .filter(TestCase::isSample)
                        .toList();
        return new ProblemDetail(problem, sampleTests);
    }

    public ProblemDetail getRandomActiveProblem(ProblemFilter filter) {
        List<Long> matchingIds = deps.problemRepository().findMatchingIds(filter.asActiveOnly());
        if (matchingIds.isEmpty()) {
            throw new ResourceNotFoundException("No active problems match the supplied filters");
        }
        int selectedIndex = deps.randomNumberPort().nextInt(matchingIds.size());
        return getActiveProblemDetail(matchingIds.get(selectedIndex));
    }

    public StarterFile getStarterFile(long problemId) {
        Problem problem = requireActiveProblem(problemId);
        return new StarterFile(
                problem.id(), problem.slug(), StarterFile.DEFAULT_FILE_NAME, problem.starterCode());
    }

    private Problem requireActiveProblem(long problemId) {
        return deps.problemRepository()
                .findById(problemId)
                .filter(Problem::active)
                .orElseThrow(
                        () -> new ResourceNotFoundException("Problem not found: " + problemId));
    }
}
