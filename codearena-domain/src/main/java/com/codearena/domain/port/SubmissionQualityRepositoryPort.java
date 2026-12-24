package com.codearena.domain.port;

import com.codearena.domain.quality.QualityFinding;
import java.util.List;

public interface SubmissionQualityRepositoryPort {

    void replaceFindings(long submissionId, List<QualityFinding> findings);

    List<QualityFinding> findBySubmissionId(long submissionId);
}
