package com.codearena.backend.web;

import com.codearena.contracts.problem.Difficulty;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.problem.ProblemFilter;
import java.util.Optional;

record ProblemSearchParams(
        Difficulty difficulty, String topic, String q, Integer page, Integer size) {

    private static final int DEFAULT_PAGE = 0;
    private static final int DEFAULT_SIZE = 20;

    ProblemFilter toFilter() {
        return ProblemFilter.activeOnly(
                Optional.ofNullable(difficulty),
                Optional.ofNullable(topic),
                Optional.ofNullable(q));
    }

    PageRequest toPageRequest() {
        return new PageRequest(
                page == null ? DEFAULT_PAGE : page, size == null ? DEFAULT_SIZE : size);
    }
}
