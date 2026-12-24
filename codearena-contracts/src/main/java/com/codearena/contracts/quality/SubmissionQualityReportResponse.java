package com.codearena.contracts.quality;

import java.util.List;

public record SubmissionQualityReportResponse(
        long submissionId,
        boolean analyzed,
        Integer qualityScore,
        int totalIssues,
        String advisoryNote,
        List<QualityFindingResponse> findings) {

    public SubmissionQualityReportResponse {
        findings = List.copyOf(findings);
    }
}
