package com.codearena.backend.persistence;

import com.codearena.contracts.problem.TestCaseVisibility;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface TestCaseJpaRepository extends JpaRepository<TestCaseJpaEntity, Long> {

    List<TestCaseJpaEntity> findByProblemIdOrderBySortOrderAsc(long problemId);

    List<TestCaseJpaEntity> findByProblemIdAndVisibilityAndActiveTrueOrderBySortOrderAsc(
            long problemId, TestCaseVisibility visibility);

    boolean existsByProblemIdAndSortOrder(long problemId, int sortOrder);
}
