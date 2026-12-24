package com.codearena.domain.port;

import com.codearena.domain.learning.RatingHistoryEntry;
import java.util.List;

public interface RatingHistoryRepositoryPort {

    RatingHistoryEntry save(RatingHistoryEntry entry);

    boolean existsBySubmissionId(long submissionId);

    List<RatingHistoryEntry> findByUserIdOrderByCreatedAtDesc(long userId);
}
