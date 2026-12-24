package com.codearena.domain.problem;

import com.codearena.domain.port.ProblemRepositoryPort;
import com.codearena.domain.port.RandomNumberPort;
import com.codearena.domain.port.TestCaseRepositoryPort;
import com.codearena.domain.port.TopicRepositoryPort;

public record ProblemCatalogDependencies(
        TopicRepositoryPort topicRepository,
        ProblemRepositoryPort problemRepository,
        TestCaseRepositoryPort testCaseRepository,
        RandomNumberPort randomNumberPort) {}
