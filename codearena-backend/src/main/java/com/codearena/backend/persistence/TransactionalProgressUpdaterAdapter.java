package com.codearena.backend.persistence;

import com.codearena.domain.learning.ProgressAndRatingService;
import com.codearena.domain.port.SubmissionProgressUpdaterPort;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.submission.Submission;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class TransactionalProgressUpdaterAdapter implements SubmissionProgressUpdaterPort {

    private final UserJpaRepository userJpaRepository;
    private final ProgressAndRatingService progressAndRatingService;

    public TransactionalProgressUpdaterAdapter(
            UserJpaRepository userJpaRepository,
            ProgressAndRatingService progressAndRatingService) {
        this.userJpaRepository = userJpaRepository;
        this.progressAndRatingService = progressAndRatingService;
    }

    @Override
    @Transactional
    public void recordEvaluatedSubmission(Submission submission, Problem problem) {
        userJpaRepository.findByIdForUpdate(submission.userId());
        progressAndRatingService.recordEvaluatedSubmission(submission, problem);
    }
}
