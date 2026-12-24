package com.codearena.backend;

import static org.assertj.core.api.Assertions.assertThat;

import com.codearena.backend.seed.ProblemCatalogSeeder;
import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.identity.UserStatus;
import com.codearena.contracts.submission.ProgrammingLanguage;
import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.domain.identity.User;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.PasswordHasherPort;
import com.codearena.domain.port.ProblemRepositoryPort;
import com.codearena.domain.port.RatingHistoryRepositoryPort;
import com.codearena.domain.port.SubmissionProgressUpdaterPort;
import com.codearena.domain.port.SubmissionRepositoryPort;
import com.codearena.domain.port.UserRepositoryPort;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.submission.Submission;
import com.codearena.domain.submission.Submission.SubmissionCompletion;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class ConcurrentEloIntegrationTest {

    @Autowired private ProblemCatalogSeeder seeder;
    @Autowired private ProblemRepositoryPort problemRepository;
    @Autowired private UserRepositoryPort userRepository;
    @Autowired private SubmissionRepositoryPort submissionRepository;
    @Autowired private RatingHistoryRepositoryPort ratingHistoryRepository;
    @Autowired private SubmissionProgressUpdaterPort progressUpdater;
    @Autowired private PasswordHasherPort passwordHasher;
    @Autowired private ClockPort clockPort;

    @Test
    void awardsFirstSolveEloStrictlyOnceUnderConcurrentAcceptedSubmissions() throws Exception {
        seeder.seedCatalog();
        Problem problem =
                problemRepository.findBySlugIgnoreCase("warehouse-crate-pair").orElseThrow();
        Instant now = clockPort.now();
        String username = "conc_" + UUID.randomUUID().toString().substring(0, 8);
        User user = createUser(username, now);
        Submission first = saveAcceptedSubmission(user.id(), problem.id(), now);
        Submission second = saveAcceptedSubmission(user.id(), problem.id(), now);

        runConcurrently(first, second, problem);

        User refreshed = userRepository.findById(user.id()).orElseThrow();
        assertThat(refreshed.rating()).isGreaterThan(User.DEFAULT_RATING);
        int awardedCount =
                (ratingHistoryRepository.existsBySubmissionId(first.id()) ? 1 : 0)
                        + (ratingHistoryRepository.existsBySubmissionId(second.id()) ? 1 : 0);
        assertThat(awardedCount).isEqualTo(1);
    }

    private void runConcurrently(Submission first, Submission second, Problem problem)
            throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<?> f1 = pool.submit(() -> invoke(ready, start, first, problem));
            Future<?> f2 = pool.submit(() -> invoke(ready, start, second, problem));
            ready.await();
            start.countDown();
            f1.get();
            f2.get();
        }
    }

    private void invoke(
            CountDownLatch ready, CountDownLatch start, Submission submission, Problem problem) {
        ready.countDown();
        try {
            start.await();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
        progressUpdater.recordEvaluatedSubmission(submission, problem);
    }

    private User createUser(String username, Instant now) {
        return userRepository.save(
                new User(
                        0L,
                        username,
                        username + "@example.com",
                        passwordHasher.hash("StrongPass1"),
                        UserRole.LEARNER,
                        UserStatus.ACTIVE,
                        User.DEFAULT_RATING,
                        now,
                        now));
    }

    private Submission saveAcceptedSubmission(long userId, long problemId, Instant now) {
        Submission queued = submissionRepository.save(newQueuedSubmission(userId, problemId, now));
        SubmissionCompletion done =
                new SubmissionCompletion(
                        SubmissionStatus.ACCEPTED, 5, 5, 100, 0, Optional.empty(), now);
        return submissionRepository.save(queued.markCompiling().markRunning().complete(done));
    }

    private Submission newQueuedSubmission(long userId, long problemId, Instant now) {
        String sha = (UUID.randomUUID().toString() + UUID.randomUUID()).replace("-", "");
        return new Submission(
                0L,
                userId,
                problemId,
                ProgrammingLanguage.JAVA,
                "Solution.java",
                "class Solution {}",
                sha,
                SubmissionStatus.QUEUED,
                0,
                0,
                0,
                0,
                Optional.empty(),
                Optional.empty(),
                now,
                Optional.empty());
    }
}
