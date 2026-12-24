package com.codearena.domain.port;

import com.codearena.domain.problem.Problem;
import com.codearena.domain.submission.Submission;

public interface SubmissionProgressUpdaterPort {

    void recordEvaluatedSubmission(Submission submission, Problem problem);
}
