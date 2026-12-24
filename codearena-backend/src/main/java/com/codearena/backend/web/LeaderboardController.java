package com.codearena.backend.web;

import com.codearena.contracts.ApiRoutes;
import com.codearena.contracts.common.PageResponse;
import com.codearena.contracts.learning.LeaderboardEntryResponse;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.learning.LeaderboardEntry;
import com.codearena.domain.learning.ProgressAndRatingService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasAnyRole('LEARNER', 'PROBLEM_AUTHOR', 'ADMIN')")
public class LeaderboardController {

    private final ProgressAndRatingService progressService;

    public LeaderboardController(ProgressAndRatingService progressService) {
        this.progressService = progressService;
    }

    @GetMapping(ApiRoutes.LEADERBOARD)
    public PageResponse<LeaderboardEntryResponse> getLeaderboard(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageSlice<LeaderboardEntry> slice =
                progressService.getLeaderboard(new PageRequest(page, size));
        return IdentityDtoMapper.toPageResponse(slice, LearningDtoMapper::toLeaderboardEntry);
    }
}
