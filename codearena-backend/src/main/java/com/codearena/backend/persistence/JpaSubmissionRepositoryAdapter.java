package com.codearena.backend.persistence;

import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.port.SubmissionRepositoryPort;
import com.codearena.domain.submission.Submission;
import com.codearena.domain.submission.SubmissionTestResult;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaSubmissionRepositoryAdapter implements SubmissionRepositoryPort {

    private final SubmissionJpaRepository submissionRepository;
    private final SubmissionTestResultJpaRepository resultRepository;

    public JpaSubmissionRepositoryAdapter(
            SubmissionJpaRepository submissionRepository,
            SubmissionTestResultJpaRepository resultRepository) {
        this.submissionRepository = submissionRepository;
        this.resultRepository = resultRepository;
    }

    @Override
    @Transactional
    public Submission save(Submission submission) {
        return submissionRepository.save(SubmissionJpaEntity.fromDomain(submission)).toDomain();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Submission> findById(long id) {
        return submissionRepository.findById(id).map(SubmissionJpaEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public PageSlice<Submission> findByUserId(long userId, PageRequest pageRequest) {
        org.springframework.data.domain.PageRequest springPage =
                org.springframework.data.domain.PageRequest.of(
                        pageRequest.page(), pageRequest.size());
        Page<SubmissionJpaEntity> page =
                submissionRepository.findByUserIdOrderByCreatedAtDescIdDesc(userId, springPage);
        List<Submission> items =
                page.getContent().stream().map(SubmissionJpaEntity::toDomain).toList();
        return new PageSlice<>(
                items,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }

    @Override
    @Transactional
    public void saveTestResults(long submissionId, List<SubmissionTestResult> results) {
        List<SubmissionTestResultJpaEntity> entities =
                results.stream()
                        .map(r -> SubmissionTestResultJpaEntity.fromDomain(submissionId, r))
                        .toList();
        resultRepository.saveAll(entities);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubmissionTestResult> findTestResultsBySubmissionId(long submissionId) {
        return resultRepository.findBySubmissionIdOrderByIdAsc(submissionId).stream()
                .map(SubmissionTestResultJpaEntity::toDomain)
                .toList();
    }
}
