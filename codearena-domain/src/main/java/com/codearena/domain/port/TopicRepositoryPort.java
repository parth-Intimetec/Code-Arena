package com.codearena.domain.port;

import com.codearena.domain.problem.Topic;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TopicRepositoryPort {

    Topic save(Topic topic);

    Optional<Topic> findById(long id);

    Optional<Topic> findByCodeIgnoreCase(String code);

    List<Topic> findAllByCodeIn(Collection<String> codes);

    List<Topic> findAllOrderByCode();

    boolean existsByCodeIgnoreCase(String code);

    long count();
}
