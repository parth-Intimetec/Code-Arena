package com.codearena.backend.persistence;

import com.codearena.contracts.problem.TestCaseVisibility;
import com.codearena.domain.port.TestCaseRepositoryPort;
import com.codearena.domain.problem.TestCase;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
public class JpaTestCaseRepositoryAdapter implements TestCaseRepositoryPort {

    private final TestCaseJpaRepository repository;

    public JpaTestCaseRepositoryAdapter(TestCaseJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public TestCase save(TestCase testCase) {
        return repository.save(TestCaseJpaEntity.fromDomain(testCase)).toDomain();
    }

    @Override
    public List<TestCase> findByProblemIdOrderBySortOrder(long problemId) {
        return repository.findByProblemIdOrderBySortOrderAsc(problemId).stream()
                .map(TestCaseJpaEntity::toDomain)
                .toList();
    }

    @Override
    public List<TestCase> findActiveByProblemIdAndVisibility(
            long problemId, TestCaseVisibility visibility) {
        return repository
                .findByProblemIdAndVisibilityAndActiveTrueOrderBySortOrderAsc(problemId, visibility)
                .stream()
                .map(TestCaseJpaEntity::toDomain)
                .toList();
    }

    @Override
    public boolean existsByProblemIdAndSortOrder(long problemId, int sortOrder) {
        return repository.existsByProblemIdAndSortOrder(problemId, sortOrder);
    }
}
