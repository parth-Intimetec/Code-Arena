package com.codearena.domain.port;

import com.codearena.domain.learning.UserTopicStats;
import java.util.List;
import java.util.Optional;

public interface UserTopicStatsRepositoryPort {

    Optional<UserTopicStats> findByUserIdAndTopicId(long userId, long topicId);

    UserTopicStats save(UserTopicStats stats);

    List<UserTopicStats> findByUserIdOrderByStreakDesc(long userId);
}
