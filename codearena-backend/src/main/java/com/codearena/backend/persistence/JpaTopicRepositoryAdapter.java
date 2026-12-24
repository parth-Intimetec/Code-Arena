package com.codearena.backend.persistence;

import com.codearena.domain.port.TopicRepositoryPort;
import com.codearena.domain.problem.Topic;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaTopicRepositoryAdapter implements TopicRepositoryPort {

    private final TopicJpaRepository repository;

    public JpaTopicRepositoryAdapter(TopicJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Topic save(Topic topic) {
        return repository.save(TopicJpaEntity.fromDomain(topic)).toDomain();
    }

    @Override
    public Optional<Topic> findById(long id) {
        return repository.findById(id).map(TopicJpaEntity::toDomain);
    }

    @Override
    public Optional<Topic> findByCodeIgnoreCase(String code) {
        return repository.findByCodeIgnoreCase(code).map(TopicJpaEntity::toDomain);
    }

    @Override
    public List<Topic> findAllByCodeIn(Collection<String> codes) {
        return repository.findAllByCodeIn(codes).stream().map(TopicJpaEntity::toDomain).toList();
    }

    @Override
    public List<Topic> findAllOrderByCode() {
        return repository.findAllByOrderByCodeAsc().stream().map(TopicJpaEntity::toDomain).toList();
    }

    @Override
    public boolean existsByCodeIgnoreCase(String code) {
        return repository.existsByCodeIgnoreCase(code);
    }

    @Override
    public long count() {
        return repository.count();
    }
}
