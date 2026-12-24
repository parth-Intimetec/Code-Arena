package com.codearena.domain.port;

import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.learning.LeaderboardEntry;

public interface LeaderboardRepositoryPort {

    PageSlice<LeaderboardEntry> findLeaderboard(PageRequest pageRequest);

    int findUserRank(long userId);
}
