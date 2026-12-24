package com.codearena.backend.config;

import com.codearena.domain.identity.AuthDependencies;
import com.codearena.domain.identity.AuthService;
import com.codearena.domain.identity.IdentityValidationPolicy;
import com.codearena.domain.identity.UserManagementDependencies;
import com.codearena.domain.identity.UserManagementService;
import com.codearena.domain.port.AuditLogPort;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.PasswordHasherPort;
import com.codearena.domain.port.ProblemHintRepositoryPort;
import com.codearena.domain.port.ProblemRepositoryPort;
import com.codearena.domain.port.RandomNumberPort;
import com.codearena.domain.port.RefreshTokenPort;
import com.codearena.domain.port.TestCaseRepositoryPort;
import com.codearena.domain.port.TokenProviderPort;
import com.codearena.domain.port.TopicRepositoryPort;
import com.codearena.domain.port.UserRepositoryPort;
import com.codearena.domain.problem.ProblemAuthoringDependencies;
import com.codearena.domain.problem.ProblemAuthoringService;
import com.codearena.domain.problem.ProblemCatalogDependencies;
import com.codearena.domain.problem.ProblemCatalogService;
import com.codearena.domain.problem.ProblemValidationPolicy;
import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DomainWiringConfig {

    @Bean
    ClockPort clockPort() {
        return Instant::now;
    }

    @Bean
    RandomNumberPort randomNumberPort() {
        return bound -> ThreadLocalRandom.current().nextInt(bound);
    }

    @Bean
    IdentityValidationPolicy identityValidationPolicy() {
        return new IdentityValidationPolicy();
    }

    @Bean
    ProblemValidationPolicy problemValidationPolicy() {
        return new ProblemValidationPolicy();
    }

    @Bean
    AuthDependencies authDependencies(
            IdentityStores stores,
            SecurityAdapters security,
            ClockPort clockPort,
            IdentityValidationPolicy validationPolicy) {
        return new AuthDependencies(
                stores.userRepository(),
                stores.refreshTokenPort(),
                security.passwordHasher(),
                security.tokenProvider(),
                stores.auditLogPort(),
                clockPort,
                validationPolicy);
    }

    @Bean
    IdentityStores identityStores(
            UserRepositoryPort userRepository,
            RefreshTokenPort refreshTokenPort,
            AuditLogPort auditLogPort) {
        return new IdentityStores(userRepository, refreshTokenPort, auditLogPort);
    }

    @Bean
    SecurityAdapters securityAdapters(
            PasswordHasherPort passwordHasher, TokenProviderPort tokenProvider) {
        return new SecurityAdapters(passwordHasher, tokenProvider);
    }

    @Bean
    AuthService authService(AuthDependencies dependencies) {
        return new AuthService(dependencies);
    }

    @Bean
    UserManagementDependencies userManagementDependencies(
            IdentityStores stores, ClockPort clockPort) {
        return new UserManagementDependencies(
                stores.userRepository(),
                stores.refreshTokenPort(),
                stores.auditLogPort(),
                clockPort);
    }

    @Bean
    UserManagementService userManagementService(UserManagementDependencies dependencies) {
        return new UserManagementService(dependencies);
    }

    @Bean
    public ProblemStores problemStores(
            TopicRepositoryPort topicRepository,
            ProblemRepositoryPort problemRepository,
            TestCaseRepositoryPort testCaseRepository,
            ProblemHintRepositoryPort hintRepository) {
        return new ProblemStores(
                topicRepository, problemRepository, testCaseRepository, hintRepository);
    }

    @Bean
    ProblemCatalogDependencies problemCatalogDependencies(
            ProblemStores stores, RandomNumberPort randomNumberPort) {
        return new ProblemCatalogDependencies(
                stores.topicRepository(),
                stores.problemRepository(),
                stores.testCaseRepository(),
                randomNumberPort);
    }

    @Bean
    ProblemCatalogService problemCatalogService(ProblemCatalogDependencies dependencies) {
        return new ProblemCatalogService(dependencies);
    }

    @Bean
    ProblemAuthoringDependencies problemAuthoringDependencies(
            ProblemStores stores,
            AuditLogPort auditLogPort,
            ClockPort clockPort,
            ProblemValidationPolicy validationPolicy) {
        return new ProblemAuthoringDependencies(
                stores.topicRepository(),
                stores.problemRepository(),
                stores.testCaseRepository(),
                stores.hintRepository(),
                auditLogPort,
                clockPort,
                validationPolicy);
    }

    @Bean
    ProblemAuthoringService problemAuthoringService(ProblemAuthoringDependencies dependencies) {
        return new ProblemAuthoringService(dependencies);
    }

    record IdentityStores(
            UserRepositoryPort userRepository,
            RefreshTokenPort refreshTokenPort,
            AuditLogPort auditLogPort) {}

    record SecurityAdapters(PasswordHasherPort passwordHasher, TokenProviderPort tokenProvider) {}

    public record ProblemStores(
            TopicRepositoryPort topicRepository,
            ProblemRepositoryPort problemRepository,
            TestCaseRepositoryPort testCaseRepository,
            ProblemHintRepositoryPort hintRepository) {}
}
