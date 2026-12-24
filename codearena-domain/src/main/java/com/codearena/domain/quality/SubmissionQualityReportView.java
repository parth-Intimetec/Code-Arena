package com.codearena.domain.quality;

import java.util.List;
import java.util.Optional;

public record SubmissionQualityReportView(
        long submissionId,
        boolean analyzed,
        Optional<Integer> qualityScore,
        String advisoryNote,
        List<QualityFinding> findings) {

    public SubmissionQualityReportView {
        findings = List.copyOf(findings);
    }
}
