package com.codearena.domain.quality;

import java.util.List;
import java.util.Optional;

public record CodeQualityReport(
        boolean analyzed, Optional<Integer> qualityScore, List<QualityFinding> findings) {

    public CodeQualityReport {
        findings = List.copyOf(findings);
    }

    public static CodeQualityReport analyzed(int score, List<QualityFinding> findings) {
        return new CodeQualityReport(true, Optional.of(score), findings);
    }

    public static CodeQualityReport unanalyzed() {
        return new CodeQualityReport(false, Optional.empty(), List.of());
    }
}
