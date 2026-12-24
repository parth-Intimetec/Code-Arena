package com.codearena.domain.quality;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.quality.QualityCategory;
import com.codearena.contracts.quality.QualitySeverity;
import com.codearena.contracts.submission.ProgrammingLanguage;
import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.port.SubmissionQualityRepositoryPort;
import com.codearena.domain.port.SubmissionRepositoryPort;
import com.codearena.domain.submission.Submission;
import com.codearena.domain.submission.SubmissionTestResult;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SubmissionQualityServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-20T12:00:00Z");
    private static final AuthenticatedActor OWNER =
            new AuthenticatedActor(10L, "alice", UserRole.LEARNER);
    private static final AuthenticatedActor OTHER =
            new AuthenticatedActor(20L, "bob", UserRole.LEARNER);
    private static final AuthenticatedActor ADMIN =
            new AuthenticatedActor(99L, "admin", UserRole.ADMIN);

    @Test
    void returnsAnalyzedReportForOwnerAndAdminAndDeniesOtherLearner() {
        // Given
        StubSubmissionRepo submissions = new StubSubmissionRepo();
        StubQualityRepo qualityRepo = new StubQualityRepo();
        submissions.put(submission(1L, OWNER.userId(), Optional.of(90)));
        qualityRepo.replaceFindings(
                1L,
                List.of(
                        new QualityFinding(
                                "UNUSED_IMPORT",
                                QualityCategory.UNUSED_CODE,
                                QualitySeverity.LOW,
                                1,
                                "Unused",
                                "Remove")));
        SubmissionQualityService service = new SubmissionQualityService(submissions, qualityRepo);

        // When
        SubmissionQualityReportView ownerView = service.getSubmissionQuality(1L, OWNER);
        SubmissionQualityReportView adminView = service.getSubmissionQuality(1L, ADMIN);

        // Then
        assertThat(ownerView.analyzed()).isTrue();
        assertThat(ownerView.qualityScore()).contains(90);
        assertThat(ownerView.findings()).hasSize(1);
        assertThat(adminView.findings()).hasSize(1);
        assertThatThrownBy(() -> service.getSubmissionQuality(1L, OTHER))
                .isInstanceOf(AccessDeniedDomainException.class);
    }

    @Test
    void returnsUnanalyzedReportWhenSubmissionHasNoQualityScore() {
        // Given
        StubSubmissionRepo submissions = new StubSubmissionRepo();
        StubQualityRepo qualityRepo = new StubQualityRepo();
        submissions.put(submission(2L, OWNER.userId(), Optional.empty()));
        SubmissionQualityService service = new SubmissionQualityService(submissions, qualityRepo);

        // When
        SubmissionQualityReportView view = service.getSubmissionQuality(2L, OWNER);

        // Then
        assertThat(view.analyzed()).isFalse();
        assertThat(view.qualityScore()).isEmpty();
        assertThat(view.findings()).isEmpty();
        assertThat(view.advisoryNote()).isNotBlank();
    }

    private Submission submission(long id, long userId, Optional<Integer> qualityScore) {
        return new Submission(
                id,
                userId,
                1L,
                ProgrammingLanguage.JAVA,
                "Solution.java",
                "public class Solution {}",
                "abc",
                SubmissionStatus.ACCEPTED,
                1,
                1,
                10,
                0,
                Optional.empty(),
                qualityScore,
                NOW,
                Optional.of(NOW));
    }

    private static final class StubSubmissionRepo implements SubmissionRepositoryPort {
        private final Map<Long, Submission> store = new HashMap<>();

        void put(Submission s) {
            store.put(s.id(), s);
        }

        @Override
        public Submission save(Submission s) {
            store.put(s.id(), s);
            return s;
        }

        @Override
        public Optional<Submission> findById(long id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public PageSlice<Submission> findByUserId(long userId, PageRequest pageRequest) {
            return new PageSlice<>(List.of(), 0, 20, 0, 0);
        }

        @Override
        public void saveTestResults(long submissionId, List<SubmissionTestResult> results) {}

        @Override
        public List<SubmissionTestResult> findTestResultsBySubmissionId(long submissionId) {
            return List.of();
        }
    }

    private static final class StubQualityRepo implements SubmissionQualityRepositoryPort {
        private final Map<Long, List<QualityFinding>> store = new HashMap<>();

        @Override
        public void replaceFindings(long submissionId, List<QualityFinding> findings) {
            store.put(submissionId, List.copyOf(findings));
        }

        @Override
        public List<QualityFinding> findBySubmissionId(long submissionId) {
            return store.getOrDefault(submissionId, List.of());
        }
    }
}
