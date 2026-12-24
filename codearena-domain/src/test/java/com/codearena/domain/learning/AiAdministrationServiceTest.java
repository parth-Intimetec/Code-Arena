package com.codearena.domain.learning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.contracts.audit.AuditAction;
import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.learning.AiProviderType;
import com.codearena.domain.audit.AuditEvent;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.port.AiRuntimeControlPort;
import com.codearena.domain.port.AuditLogPort;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class AiAdministrationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-23T12:00:00Z");
    private static final AuthenticatedActor ADMIN =
            new AuthenticatedActor(1L, "admin", UserRole.ADMIN);
    private static final AuthenticatedActor LEARNER =
            new AuthenticatedActor(2L, "learner", UserRole.LEARNER);
    private static final AuthenticatedActor AUTHOR =
            new AuthenticatedActor(3L, "author", UserRole.PROBLEM_AUTHOR);

    @Test
    void allowsAdminToInspectStatusAndToggleKillSwitchWithAudit() {
        FakeRuntimeControl control = new FakeRuntimeControl(true);
        RecordingAuditLog auditLog = new RecordingAuditLog();
        AiAdministrationService service = new AiAdministrationService(control, auditLog, () -> NOW);

        AiStatusView initial = service.getStatus(ADMIN);
        AiStatusView disabled =
                service.updateKillSwitch(false, ADMIN, new RequestContext("127.0.0.1"));

        assertThat(initial.enabled()).isTrue();
        assertThat(disabled.enabled()).isFalse();
        assertThat(disabled.provider()).isEqualTo(AiProviderType.GEMINI);
        assertThat(auditLog.events)
                .hasSize(1)
                .first()
                .extracting(AuditEvent::action)
                .isEqualTo(AuditAction.AI_KILL_SWITCH_UPDATED);
    }

    @Test
    void rejectsNonAdminActors() {
        FakeRuntimeControl control = new FakeRuntimeControl(true);
        RecordingAuditLog auditLog = new RecordingAuditLog();
        AiAdministrationService service = new AiAdministrationService(control, auditLog, () -> NOW);
        RequestContext context = new RequestContext("127.0.0.1");

        assertThatThrownBy(() -> service.getStatus(LEARNER))
                .isInstanceOf(AccessDeniedDomainException.class);
        assertThatThrownBy(() -> service.updateKillSwitch(false, AUTHOR, context))
                .isInstanceOf(AccessDeniedDomainException.class);
        assertThat(control.enabled).isTrue();
        assertThat(auditLog.events).isEmpty();
    }

    private static final class FakeRuntimeControl implements AiRuntimeControlPort {
        private boolean enabled;

        private FakeRuntimeControl(boolean enabled) {
            this.enabled = enabled;
        }

        @Override
        public boolean isAiEnabled() {
            return enabled;
        }

        @Override
        public void setAiEnabled(boolean nextEnabled) {
            this.enabled = nextEnabled;
        }

        @Override
        public AiProviderType activeProvider() {
            return AiProviderType.GEMINI;
        }

        @Override
        public String circuitBreakerState() {
            return "CLOSED";
        }
    }

    private static final class RecordingAuditLog implements AuditLogPort {
        private final List<AuditEvent> events = new ArrayList<>();

        @Override
        public void record(AuditEvent event) {
            events.add(event);
        }

        @Override
        public PageSlice<AuditEvent> findLatest(PageRequest pageRequest) {
            return new PageSlice<>(events, 0, 20, events.size(), 1);
        }
    }
}
