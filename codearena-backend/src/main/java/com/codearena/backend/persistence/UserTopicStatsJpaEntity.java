package com.codearena.backend.persistence;

import com.codearena.domain.learning.UserTopicStats;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "user_topic_stats")
public class UserTopicStatsJpaEntity {

    @EmbeddedId private UserTopicStatsId id;

    @Column(name = "attempted_problems", nullable = false)
    private int attemptedProblems;

    @Column(name = "solved_problems", nullable = false)
    private int solvedProblems;

    @Column(name = "recent_failure_streak", nullable = false)
    private int recentFailureStreak;

    @Column(name = "last_attempted_at", nullable = false)
    private Instant lastAttemptedAt;

    protected UserTopicStatsJpaEntity() {}

    static UserTopicStatsJpaEntity fromDomain(UserTopicStats stats) {
        UserTopicStatsJpaEntity entity = new UserTopicStatsJpaEntity();
        entity.id = new UserTopicStatsId(stats.userId(), stats.topicId());
        entity.attemptedProblems = stats.attemptedProblems();
        entity.solvedProblems = stats.solvedProblems();
        entity.recentFailureStreak = stats.recentFailureStreak();
        entity.lastAttemptedAt = stats.lastAttemptedAt();
        return entity;
    }

    UserTopicStats toDomain() {
        return new UserTopicStats(
                id.getUserId(),
                id.getTopicId(),
                attemptedProblems,
                solvedProblems,
                recentFailureStreak,
                lastAttemptedAt);
    }
}
