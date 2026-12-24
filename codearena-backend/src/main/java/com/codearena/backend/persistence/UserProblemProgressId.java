package com.codearena.backend.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class UserProblemProgressId implements Serializable {

    @Column(name = "user_id", nullable = false)
    private long userId;

    @Column(name = "problem_id", nullable = false)
    private long problemId;

    protected UserProblemProgressId() {}

    public UserProblemProgressId(long userId, long problemId) {
        this.userId = userId;
        this.problemId = problemId;
    }

    public long getUserId() {
        return userId;
    }

    public long getProblemId() {
        return problemId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof UserProblemProgressId other)) {
            return false;
        }
        return userId == other.userId && problemId == other.problemId;
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, problemId);
    }
}
