package com.codearena.domain.quality;

import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.exception.ResourceNotFoundException;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.port.SubmissionQualityRepositoryPort;
import com.codearena.domain.port.SubmissionRepositoryPort;
import com.codearena.domain.submission.Submission;
import java.util.List;
import java.util.Optional;

public class SubmissionQualityService {

    public static final String ADVISORY_NOTE =
            "Static code quality findings are advisory heuristics independent of functional test"
                    + " verdicts and do not prove algorithmic optimality.";

    private final SubmissionRepositoryPort submissionRepository;
    private final SubmissionQualityRepositoryPort qualityRepository;

    public SubmissionQualityService(
            SubmissionRepositoryPort submissionRepository,
            SubmissionQualityRepositoryPort qualityRepository) {
        this.submissionRepository = submissionRepository;
        this.qualityRepository = qualityRepository;
    }

    public SubmissionQualityReportView getSubmissionQuality(
            long submissionId, AuthenticatedActor actor) {
        Submission submission =
                submissionRepository
                        .findById(submissionId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Submission not found: " + submissionId));
        if (!actor.isAdmin() && submission.userId() != actor.userId()) {
            throw new AccessDeniedDomainException(
                    "You do not have permission to view this quality report");
        }
        if (submission.qualityScore().isEmpty()) {
            return new SubmissionQualityReportView(
                    submission.id(), false, Optional.empty(), ADVISORY_NOTE, List.of());
        }
        List<QualityFinding> findings = qualityRepository.findBySubmissionId(submissionId);
        return new SubmissionQualityReportView(
                submission.id(), true, submission.qualityScore(), ADVISORY_NOTE, findings);
    }
}
