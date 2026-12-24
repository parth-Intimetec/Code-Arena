package com.codearena.backend.persistence;

import com.codearena.domain.audit.AuditEvent;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.port.AuditLogPort;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaAuditLogAdapter implements AuditLogPort {

    private final AuditLogJpaRepository repository;

    public JpaAuditLogAdapter(AuditLogJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void record(AuditEvent event) {
        repository.save(AuditLogJpaEntity.fromDomain(event));
    }

    @Override
    public PageSlice<AuditEvent> findLatest(PageRequest pageRequest) {
        org.springframework.data.domain.PageRequest springPage =
                org.springframework.data.domain.PageRequest.of(
                        pageRequest.page(), pageRequest.size());
        Page<AuditLogJpaEntity> page = repository.findAllByOrderByCreatedAtDescIdDesc(springPage);
        List<AuditEvent> items =
                page.getContent().stream().map(AuditLogJpaEntity::toDomain).toList();
        return new PageSlice<>(
                items,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
