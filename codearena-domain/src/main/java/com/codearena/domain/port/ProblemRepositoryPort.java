package com.codearena.domain.port;

import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.problem.ProblemFilter;
import java.util.List;
import java.util.Optional;

public interface ProblemRepositoryPort {

    Problem save(Problem problem);

    Optional<Problem> findById(long id);

    Optional<Problem> findBySlugIgnoreCase(String slug);

    boolean existsBySlugIgnoreCase(String slug);

    PageSlice<Problem> findAll(ProblemFilter filter, PageRequest pageRequest);

    List<Long> findMatchingIds(ProblemFilter filter);

    long count();
}
