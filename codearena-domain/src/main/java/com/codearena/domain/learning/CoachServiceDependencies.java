package com.codearena.domain.learning;

import com.codearena.domain.port.AiCoachPort;
import com.codearena.domain.port.AiRuntimeControlPort;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.ProblemHintRepositoryPort;
import com.codearena.domain.port.ProblemRepositoryPort;
import com.codearena.domain.port.SubmissionQualityRepositoryPort;
import com.codearena.domain.port.SubmissionRepositoryPort;
import com.codearena.domain.port.UserProgressRepositoryPort;

public record CoachServiceDependencies(
        ProblemRepositoryPort problemRepository,
        ProblemHintRepositoryPort hintRepository,
        SubmissionRepositoryPort submissionRepository,
        SubmissionQualityRepositoryPort qualityRepository,
        UserProgressRepositoryPort progressRepository,
        AiCoachPort aiCoachPort,
        AiRuntimeControlPort aiRuntimeControl,
        CodeLeakGuardPolicy codeLeakGuard,
        ClockPort clockPort) {}
