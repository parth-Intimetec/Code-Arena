package com.codearena.domain.port;

import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.submission.Submission;
import com.codearena.domain.submission.SubmissionTestResult;
import java.util.List;
import java.util.Optional;

public interface SubmissionRepositoryPort {

    Submission save(Submission submission);

    Optional<Submission> findById(long id);

    PageSlice<Submission> findByUserId(long userId, PageRequest pageRequest);

    void saveTestResults(long submissionId, List<SubmissionTestResult> results);

    List<SubmissionTestResult> findTestResultsBySubmissionId(long submissionId);
}
