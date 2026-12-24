package com.codearena.backend.persistence;

import com.codearena.domain.problem.ProblemHint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "problem_hints")
public class ProblemHintJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "problem_id", nullable = false)
    private long problemId;

    @Column(name = "hint_level", nullable = false)
    private byte hintLevel;

    @Column(name = "content_md", nullable = false, columnDefinition = "TEXT")
    private String contentMd;

    protected ProblemHintJpaEntity() {}

    static ProblemHintJpaEntity create(long problemId, int hintLevel, String contentMd) {
        ProblemHintJpaEntity entity = new ProblemHintJpaEntity();
        entity.problemId = problemId;
        entity.hintLevel = (byte) hintLevel;
        entity.contentMd = contentMd;
        return entity;
    }

    void updateContent(String contentMd) {
        this.contentMd = contentMd;
    }

    ProblemHint toDomain() {
        return new ProblemHint(id, problemId, hintLevel, contentMd);
    }
}
