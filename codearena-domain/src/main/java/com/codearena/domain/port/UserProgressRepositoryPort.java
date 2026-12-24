package com.codearena.domain.port;

import com.codearena.domain.learning.UserProblemProgress;
import java.util.List;
import java.util.Optional;

public interface UserProgressRepositoryPort {

    Optional<UserProblemProgress> findByUserIdAndProblemId(long userId, long problemId);

    UserProblemProgress save(UserProblemProgress progress);

    List<UserProblemProgress> findByUserId(long userId);

    int countSolvedByUserId(long userId);
}
