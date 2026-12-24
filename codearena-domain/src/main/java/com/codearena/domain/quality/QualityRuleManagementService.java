package com.codearena.domain.quality;

import com.codearena.contracts.audit.AuditAction;
import com.codearena.domain.audit.AuditEvent;
import com.codearena.domain.audit.AuditEvent.AuditRecordContext;
import com.codearena.domain.audit.AuditEvent.Target;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.exception.DomainValidationException;
import com.codearena.domain.exception.ResourceNotFoundException;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.port.AuditLogPort;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.QualityRuleRepositoryPort;
import java.time.Instant;
import java.util.List;

public class QualityRuleManagementService {

    private static final int MIN_PENALTY = 0;
    private static final int MAX_PENALTY = 50;

    private final QualityRuleRepositoryPort ruleRepository;
    private final AuditLogPort auditLogPort;
    private final ClockPort clockPort;

    public QualityRuleManagementService(
            QualityRuleRepositoryPort ruleRepository,
            AuditLogPort auditLogPort,
            ClockPort clockPort) {
        this.ruleRepository = ruleRepository;
        this.auditLogPort = auditLogPort;
        this.clockPort = clockPort;
    }

    public List<QualityRuleConfig> listRules(AuthenticatedActor actor) {
        requireAdmin(actor);
        return ruleRepository.findAllOrderByRuleCode();
    }

    public QualityRuleConfig updateRule(
            String ruleCode,
            UpdateQualityRuleCommand command,
            AuthenticatedActor actor,
            RequestContext context) {
        requireAdmin(actor);
        validateCommand(command);
        QualityRuleConfig existing =
                ruleRepository
                        .findByRuleCodeIgnoreCase(ruleCode.trim())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Quality rule not found: " + ruleCode));
        Instant now = clockPort.now();
        QualityRuleConfig saved =
                ruleRepository.save(existing.applyUpdate(command, actor.userId(), now));
        recordAudit(saved, actor, context, now);
        return saved;
    }

    private void requireAdmin(AuthenticatedActor actor) {
        if (!actor.isAdmin()) {
            throw new AccessDeniedDomainException("Administrator privileges required");
        }
    }

    private void validateCommand(UpdateQualityRuleCommand command) {
        if (command.penaltyPoints() < MIN_PENALTY || command.penaltyPoints() > MAX_PENALTY) {
            throw new DomainValidationException(
                    "INVALID_PENALTY_POINTS",
                    "Penalty points must be between " + MIN_PENALTY + " and " + MAX_PENALTY);
        }
        String trimmed = command.configJson() == null ? "" : command.configJson().trim();
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
            throw new DomainValidationException(
                    "INVALID_RULE_CONFIG", "Rule configJson must be a valid JSON object");
        }
    }

    private void recordAudit(
            QualityRuleConfig saved,
            AuthenticatedActor actor,
            RequestContext context,
            Instant now) {
        String metadata =
                "{\"enabled\":"
                        + saved.enabled()
                        + ",\"penaltyPoints\":"
                        + saved.penaltyPoints()
                        + "}";
        Target target = new Target("QUALITY_RULE", saved.ruleCode(), metadata);
        AuditRecordContext auditContext =
                new AuditRecordContext(AuditAction.QUALITY_RULE_UPDATED, context, now);
        auditLogPort.record(AuditEvent.forActor(actor, target, auditContext));
    }
}
