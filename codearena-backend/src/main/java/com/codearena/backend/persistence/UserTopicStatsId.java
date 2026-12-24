package com.codearena.backend.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class UserTopicStatsId implements Serializable {

    @Column(name = "user_id", nullable = false)
    private long userId;

    @Column(name = "topic_id", nullable = false)
    private long topicId;

    protected UserTopicStatsId() {}

    public UserTopicStatsId(long userId, long topicId) {
        this.userId = userId;
        this.topicId = topicId;
    }

    public long getUserId() {
        return userId;
    }

    public long getTopicId() {
        return topicId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof UserTopicStatsId other)) {
            return false;
        }
        return userId == other.userId && topicId == other.topicId;
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, topicId);
    }
}
