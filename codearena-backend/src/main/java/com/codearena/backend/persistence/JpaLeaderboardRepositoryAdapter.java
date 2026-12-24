package com.codearena.backend.persistence;

import com.codearena.contracts.identity.UserStatus;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.identity.User;
import com.codearena.domain.learning.LeaderboardEntry;
import com.codearena.domain.port.LeaderboardRepositoryPort;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaLeaderboardRepositoryAdapter implements LeaderboardRepositoryPort {

    private final UserJpaRepository userRepository;
    private final UserProblemProgressJpaRepository progressRepository;

    public JpaLeaderboardRepositoryAdapter(
            UserJpaRepository userRepository, UserProblemProgressJpaRepository progressRepository) {
        this.userRepository = userRepository;
        this.progressRepository = progressRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public PageSlice<LeaderboardEntry> findLeaderboard(PageRequest pageRequest) {
        org.springframework.data.domain.PageRequest springPage =
                org.springframework.data.domain.PageRequest.of(
                        pageRequest.page(), pageRequest.size());
        Page<UserJpaEntity> page =
                userRepository.findByStatusOrderByRatingDescIdAsc(UserStatus.ACTIVE, springPage);
        List<LeaderboardEntry> entries = new ArrayList<>(page.getContent().size());
        int startRank = page.getNumber() * page.getSize() + 1;
        for (int i = 0; i < page.getContent().size(); i++) {
            entries.add(toEntry(startRank + i, page.getContent().get(i)));
        }
        return new PageSlice<>(
                entries,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public int findUserRank(long userId) {
        return userRepository
                .findById(userId)
                .map(entity -> entity.toDomain().rating())
                .map(rating ->
                        (int) userRepository.countHigherRanked(UserStatus.ACTIVE, rating, userId)
                                + 1)
                .orElse(0);
    }

    private LeaderboardEntry toEntry(int rank, UserJpaEntity entity) {
        User user = entity.toDomain();
        int solved = progressRepository.countByIdUserIdAndFirstAcceptedAtIsNotNull(user.id());
        return new LeaderboardEntry(rank, user.id(), user.username(), user.rating(), solved);
    }
}
