package com.codearena.backend.persistence;

import com.codearena.contracts.problem.ComparisonPolicy;
import com.codearena.contracts.problem.Difficulty;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.problem.Topic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Entity
@Table(name = "problems")
public class ProblemJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "slug", nullable = false, length = 100, unique = true)
    private String slug;

    @Column(name = "title", nullable = false, length = 140)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty", nullable = false, length = 20)
    private Difficulty difficulty;

    @Column(name = "difficulty_rating", nullable = false)
    private int difficultyRating;

    @Column(name = "description_md", nullable = false, columnDefinition = "TEXT")
    private String descriptionMd;

    @Column(name = "constraints_json", nullable = false, columnDefinition = "TEXT")
    private String constraintsJson;

    @Column(name = "starter_code", nullable = false, columnDefinition = "TEXT")
    private String starterCode;

    @Column(name = "driver_code", columnDefinition = "LONGTEXT")
    private String driverCode;

    @Column(name = "time_limit_ms", nullable = false)
    private int timeLimitMs;

    @Column(name = "memory_limit_kb", nullable = false)
    private int memoryLimitKb;

    @Enumerated(EnumType.STRING)
    @Column(name = "comparison_policy", nullable = false, length = 30)
    private ComparisonPolicy comparisonPolicy;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "created_by")
    private Long createdBy;

    @ManyToMany
    @JoinTable(
            name = "problem_topics",
            joinColumns = @JoinColumn(name = "problem_id"),
            inverseJoinColumns = @JoinColumn(name = "topic_id"))
    private Set<TopicJpaEntity> topics = new LinkedHashSet<>();

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ProblemJpaEntity() {}

    static ProblemJpaEntity fromDomain(
            Problem problem, String constraintsJson, Set<TopicJpaEntity> topicEntities) {
        ProblemJpaEntity entity = new ProblemJpaEntity();
        entity.id = problem.id() > 0 ? problem.id() : null;
        entity.slug = problem.slug();
        entity.title = problem.title();
        entity.difficulty = problem.difficulty();
        entity.difficultyRating = problem.difficultyRating();
        entity.descriptionMd = problem.descriptionMd();
        entity.constraintsJson = constraintsJson;
        entity.starterCode = problem.starterCode();
        entity.driverCode = problem.driverCode().orElse(null);
        entity.timeLimitMs = problem.timeLimitMs();
        entity.memoryLimitKb = problem.memoryLimitKb();
        entity.comparisonPolicy = problem.comparisonPolicy();
        entity.active = problem.active();
        entity.createdBy = problem.createdBy().orElse(null);
        entity.topics = topicEntities;
        entity.createdAt = problem.createdAt();
        entity.updatedAt = problem.updatedAt();
        return entity;
    }

    Problem toDomain(List<String> constraints) {
        List<Topic> mappedTopics =
                topics.stream()
                        .map(TopicJpaEntity::toDomain)
                        .sorted(Comparator.comparing(Topic::code))
                        .toList();
        return new Problem(
                id,
                slug,
                title,
                difficulty,
                difficultyRating,
                descriptionMd,
                constraints,
                starterCode,
                timeLimitMs,
                memoryLimitKb,
                comparisonPolicy,
                active,
                Optional.ofNullable(createdBy),
                mappedTopics,
                createdAt,
                updatedAt,
                Optional.ofNullable(driverCode));
    }

    Long getId() {
        return id;
    }

    String getConstraintsJson() {
        return constraintsJson;
    }
}
