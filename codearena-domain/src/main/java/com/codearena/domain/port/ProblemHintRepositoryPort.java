package com.codearena.domain.port;

import com.codearena.domain.problem.ProblemHint;
import java.util.List;

public interface ProblemHintRepositoryPort {

    ProblemHint upsert(ProblemHint hint);

    List<ProblemHint> findByProblemIdOrderByHintLevel(long problemId);
}
