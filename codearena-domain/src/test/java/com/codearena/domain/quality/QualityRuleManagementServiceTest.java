package com.codearena.domain.quality;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.contracts.audit.AuditAction;
import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.quality.QualityCategory;
import com.codearena.contracts.quality.QualitySeverity;
import com.codearena.domain.audit.AuditEvent;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.exception.DomainValidationException;
import com.codearena.domain.exception.ResourceNotFoundException;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.port.AuditLogPort;
import com.codearena.domain.port.QualityRuleRepositoryPort;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class QualityRuleManagementServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-20T12:00:00Z");
    private static final RequestContext CTX = new RequestContext("127.0.0.1");
    private static final AuthenticatedActor ADMIN =
            new AuthenticatedActor(1L, "admin", UserRole.ADMIN);
    private static final AuthenticatedActor LEARNER =
            new AuthenticatedActor(2L, "learner", UserRole.LEARNER);
    private static final AuthenticatedActor AUTHOR =
            new AuthenticatedActor(3L, "author", UserRole.PROBLEM_AUTHOR);

    private InMemoryRuleRepo repo;
    private RecordingAudit audit;
    private QualityRuleManagementService service;

    @BeforeEach
    void setUp() {
        repo = new InMemoryRuleRepo();
        audit = new RecordingAudit();
        service = new QualityRuleManagementService(repo, audit, () -> NOW);
        repo.save(
                new QualityRuleConfig(
                        1L,
                        "UNUSED_IMPORT",
                        QualityCategory.UNUSED_CODE,
                        "Unused import",
                        QualitySeverity.LOW,
                        5,
                        true,
                        "{}",
                        Optional.empty(),
                        NOW));
    }

    @Test
    void deniesLearnerAndProblemAuthorFromListingOrUpdatingRules() {
        // Given
        UpdateQualityRuleCommand cmd =
                new UpdateQualityRuleCommand(QualitySeverity.HIGH, 15, false, "{}");

        // When / Then
        assertThatThrownBy(() -> service.listRules(LEARNER))
                .isInstanceOf(AccessDeniedDomainException.class);
        assertThatThrownBy(() -> service.listRules(AUTHOR))
                .isInstanceOf(AccessDeniedDomainException.class);
        assertThatThrownBy(() -> service.updateRule("UNUSED_IMPORT", cmd, LEARNER, CTX))
                .isInstanceOf(AccessDeniedDomainException.class);
        assertThatThrownBy(() -> service.updateRule("UNUSED_IMPORT", cmd, AUTHOR, CTX))
                .isInstanceOf(AccessDeniedDomainException.class);
    }

    @Test
    void updatesRuleRecordsAuditAndValidatesBounds() {
        // Given
        UpdateQualityRuleCommand valid =
                new UpdateQualityRuleCommand(QualitySeverity.MEDIUM, 12, false, "{\"a\":1}");
        UpdateQualityRuleCommand badPenalty =
                new UpdateQualityRuleCommand(QualitySeverity.LOW, 51, true, "{}");
        UpdateQualityRuleCommand badJson =
                new UpdateQualityRuleCommand(QualitySeverity.LOW, 5, true, "not-json");

        // When
        QualityRuleConfig updated = service.updateRule("UNUSED_IMPORT", valid, ADMIN, CTX);

        // Then
        assertThat(updated.enabled()).isFalse();
        assertThat(updated.penaltyPoints()).isEqualTo(12);
        assertThat(updated.severity()).isEqualTo(QualitySeverity.MEDIUM);
        assertThat(audit.events)
                .extracting(AuditEvent::action)
                .containsExactly(AuditAction.QUALITY_RULE_UPDATED);
        assertThatThrownBy(() -> service.updateRule("UNUSED_IMPORT", badPenalty, ADMIN, CTX))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> service.updateRule("UNUSED_IMPORT", badJson, ADMIN, CTX))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> service.updateRule("MISSING", valid, ADMIN, CTX))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private static final class InMemoryRuleRepo implements QualityRuleRepositoryPort {
        private final Map<String, QualityRuleConfig> store = new HashMap<>();

        @Override
        public List<QualityRuleConfig> findAllOrderByRuleCode() {
            return List.copyOf(store.values());
        }

        @Override
        public List<QualityRuleConfig> findAllEnabledOrderByRuleCode() {
            return store.values().stream().filter(QualityRuleConfig::enabled).toList();
        }

        @Override
        public Optional<QualityRuleConfig> findByRuleCodeIgnoreCase(String ruleCode) {
            return store.values().stream()
                    .filter(r -> r.ruleCode().equalsIgnoreCase(ruleCode))
                    .findFirst();
        }

        @Override
        public QualityRuleConfig save(QualityRuleConfig rule) {
            store.put(rule.ruleCode(), rule);
            return rule;
        }
    }

    private static final class RecordingAudit implements AuditLogPort {
        private final List<AuditEvent> events = new ArrayList<>();

        @Override
        public void record(AuditEvent event) {
            events.add(event);
        }

        @Override
        public PageSlice<AuditEvent> findLatest(PageRequest pageRequest) {
            return new PageSlice<>(List.copyOf(events), 0, 20, events.size(), 1);
        }
    }
}
