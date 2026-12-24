package com.codearena.backend.persistence;

import com.codearena.domain.problem.Topic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "topics")
public class TopicJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, length = 64, unique = true)
    private String code;

    @Column(name = "name", nullable = false, length = 80)
    private String name;

    @Column(name = "description", nullable = false, length = 255)
    private String description;

    protected TopicJpaEntity() {}

    public static TopicJpaEntity fromDomain(Topic topic) {
        TopicJpaEntity entity = new TopicJpaEntity();
        entity.id = topic.id() > 0 ? topic.id() : null;
        entity.code = topic.code();
        entity.name = topic.name();
        entity.description = topic.description();
        return entity;
    }

    public Topic toDomain() {
        return new Topic(id, code, name, description);
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }
}
