package com.codearena.domain.problem;

import com.codearena.domain.port.AuditLogPort;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.ProblemHintRepositoryPort;
import com.codearena.domain.port.ProblemRepositoryPort;
import com.codearena.domain.port.TestCaseRepositoryPort;
import com.codearena.domain.port.TopicRepositoryPort;

public record ProblemAuthoringDependencies(
        TopicRepositoryPort topicRepository,
        ProblemRepositoryPort problemRepository,
        TestCaseRepositoryPort testCaseRepository,
        ProblemHintRepositoryPort hintRepository,
        AuditLogPort auditLogPort,
        ClockPort clockPort,
        ProblemValidationPolicy validationPolicy) {}
