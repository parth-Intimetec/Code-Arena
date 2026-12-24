package com.codearena.backend.persistence;

import com.codearena.domain.port.SubmissionQualityRepositoryPort;
import com.codearena.domain.quality.QualityFinding;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaSubmissionQualityRepositoryAdapter implements SubmissionQualityRepositoryPort {

    private final SubmissionQualityFindingJpaRepository repository;

    public JpaSubmissionQualityRepositoryAdapter(SubmissionQualityFindingJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void replaceFindings(long submissionId, List<QualityFinding> findings) {
        repository.deleteBySubmissionId(submissionId);
        List<SubmissionQualityFindingJpaEntity> entities =
                findings.stream()
                        .map(f -> SubmissionQualityFindingJpaEntity.fromDomain(submissionId, f))
                        .toList();
        if (!entities.isEmpty()) {
            repository.saveAll(entities);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<QualityFinding> findBySubmissionId(long submissionId) {
        return repository.findBySubmissionIdOrderByLineNumberAscIdAsc(submissionId).stream()
                .map(SubmissionQualityFindingJpaEntity::toDomain)
                .toList();
    }
}
