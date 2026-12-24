package com.codearena.backend.persistence;

import com.codearena.domain.learning.UserProblemProgress;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;

@Entity
@Table(name = "user_problem_progress")
public class UserProblemProgressJpaEntity {

    @EmbeddedId private UserProblemProgressId id;

    @Column(name = "attempts_count", nullable = false)
    private int attemptsCount;

    @Column(name = "first_accepted_at")
    private Instant firstAcceptedAt;

    @Column(name = "best_time_ms")
    private Integer bestTimeMs;

    @Column(name = "best_quality_score")
    private Integer bestQualityScore;

    @Column(name = "highest_hint_level_used", nullable = false)
    private byte highestHintLevelUsed;

    @Column(name = "last_attempted_at", nullable = false)
    private Instant lastAttemptedAt;

    protected UserProblemProgressJpaEntity() {}

    static UserProblemProgressJpaEntity fromDomain(UserProblemProgress progress) {
        UserProblemProgressJpaEntity entity = new UserProblemProgressJpaEntity();
        entity.id = new UserProblemProgressId(progress.userId(), progress.problemId());
        entity.attemptsCount = progress.attemptsCount();
        entity.firstAcceptedAt = progress.firstAcceptedAt().orElse(null);
        entity.bestTimeMs = progress.bestTimeMs().orElse(null);
        entity.bestQualityScore = progress.bestQualityScore().orElse(null);
        entity.highestHintLevelUsed = (byte) progress.highestHintLevelUsed();
        entity.lastAttemptedAt = progress.lastAttemptedAt();
        return entity;
    }

    UserProblemProgress toDomain() {
        return new UserProblemProgress(
                id.getUserId(),
                id.getProblemId(),
                attemptsCount,
                Optional.ofNullable(firstAcceptedAt),
                Optional.ofNullable(bestTimeMs),
                Optional.ofNullable(bestQualityScore),
                highestHintLevelUsed,
                lastAttemptedAt);
    }
}
