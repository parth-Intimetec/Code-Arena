package com.codearena.domain.port;

import com.codearena.domain.audit.AuditEvent;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;

public interface AuditLogPort {

    void record(AuditEvent event);

    PageSlice<AuditEvent> findLatest(PageRequest pageRequest);
}
