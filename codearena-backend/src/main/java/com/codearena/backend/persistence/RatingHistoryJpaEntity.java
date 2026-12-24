package com.codearena.backend.persistence;

import com.codearena.domain.learning.RatingHistoryEntry;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "rating_history")
public class RatingHistoryJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private long userId;

    @Column(name = "submission_id", nullable = false, unique = true)
    private long submissionId;

    @Column(name = "old_rating", nullable = false)
    private int oldRating;

    @Column(name = "new_rating", nullable = false)
    private int newRating;

    @Column(name = "delta", nullable = false)
    private int delta;

    @Column(name = "formula_version", nullable = false, length = 32)
    private String formulaVersion;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected RatingHistoryJpaEntity() {}

    static RatingHistoryJpaEntity fromDomain(RatingHistoryEntry entry) {
        RatingHistoryJpaEntity entity = new RatingHistoryJpaEntity();
        entity.id = entry.id() > 0 ? entry.id() : null;
        entity.userId = entry.userId();
        entity.submissionId = entry.submissionId();
        entity.oldRating = entry.oldRating();
        entity.newRating = entry.newRating();
        entity.delta = entry.delta();
        entity.formulaVersion = entry.formulaVersion();
        entity.createdAt = entry.createdAt();
        return entity;
    }

    RatingHistoryEntry toDomain() {
        return new RatingHistoryEntry(
                id, userId, submissionId, oldRating, newRating, delta, formulaVersion, createdAt);
    }
}
