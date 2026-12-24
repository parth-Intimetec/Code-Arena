package com.codearena.backend.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

interface AuditLogJpaRepository extends Repository<AuditLogJpaEntity, Long> {

    AuditLogJpaEntity save(AuditLogJpaEntity entity);

    Page<AuditLogJpaEntity> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);
}
