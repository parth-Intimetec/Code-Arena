package com.codearena.domain.port;

import com.codearena.contracts.problem.TestCaseVisibility;
import com.codearena.domain.problem.TestCase;
import java.util.List;

public interface TestCaseRepositoryPort {

    TestCase save(TestCase testCase);

    List<TestCase> findByProblemIdOrderBySortOrder(long problemId);

    List<TestCase> findActiveByProblemIdAndVisibility(
            long problemId, TestCaseVisibility visibility);

    boolean existsByProblemIdAndSortOrder(long problemId, int sortOrder);
}
