package com.codearena.domain.submission;

import com.codearena.domain.port.AuditLogPort;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.CodeSecurityScannerPort;
import com.codearena.domain.port.ProblemRepositoryPort;
import com.codearena.domain.port.SubmissionDispatcherPort;
import com.codearena.domain.port.SubmissionRateLimiterPort;
import com.codearena.domain.port.SubmissionRepositoryPort;
import com.codearena.domain.port.TestCaseRepositoryPort;

public record SubmissionDependencies(
        SubmissionRepositoryPort submissionRepository,
        ProblemRepositoryPort problemRepository,
        TestCaseRepositoryPort testCaseRepository,
        CodeSecurityScannerPort securityScanner,
        SubmissionDispatcherPort dispatcher,
        SubmissionRateLimiterPort rateLimiter,
        AuditLogPort auditLogPort,
        ClockPort clockPort,
        SubmissionValidationPolicy validationPolicy) {}
