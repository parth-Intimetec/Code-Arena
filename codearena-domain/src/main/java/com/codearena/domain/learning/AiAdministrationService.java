package com.codearena.domain.learning;

import com.codearena.contracts.audit.AuditAction;
import com.codearena.domain.audit.AuditEvent;
import com.codearena.domain.audit.AuditEvent.AuditRecordContext;
import com.codearena.domain.audit.AuditEvent.Target;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.port.AiRuntimeControlPort;
import com.codearena.domain.port.AuditLogPort;
import com.codearena.domain.port.ClockPort;

public class AiAdministrationService {

    private final AiRuntimeControlPort runtimeControl;
    private final AuditLogPort auditLogPort;
    private final ClockPort clockPort;

    public AiAdministrationService(
            AiRuntimeControlPort runtimeControl, AuditLogPort auditLogPort, ClockPort clockPort) {
        this.runtimeControl = runtimeControl;
        this.auditLogPort = auditLogPort;
        this.clockPort = clockPort;
    }

    public AiStatusView getStatus(AuthenticatedActor actor) {
        requireAdmin(actor);
        return currentStatus();
    }

    public AiStatusView updateKillSwitch(
            boolean enabled, AuthenticatedActor actor, RequestContext context) {
        requireAdmin(actor);
        runtimeControl.setAiEnabled(enabled);
        Target target = new Target("AI_CONFIG", "global", "{\"enabled\":" + enabled + "}");
        AuditRecordContext auditContext =
                new AuditRecordContext(
                        AuditAction.AI_KILL_SWITCH_UPDATED, context, clockPort.now());
        auditLogPort.record(AuditEvent.forActor(actor, target, auditContext));
        return currentStatus();
    }

    private AiStatusView currentStatus() {
        return new AiStatusView(
                runtimeControl.activeProvider(),
                runtimeControl.isAiEnabled(),
                runtimeControl.circuitBreakerState());
    }

    private void requireAdmin(AuthenticatedActor actor) {
        if (!actor.isAdmin()) {
            throw new AccessDeniedDomainException("Administrator privileges required");
        }
    }
}
