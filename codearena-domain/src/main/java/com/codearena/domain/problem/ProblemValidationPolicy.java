package com.codearena.domain.problem;

import com.codearena.contracts.problem.Difficulty;
import com.codearena.domain.exception.DomainValidationException;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

public class ProblemValidationPolicy {

    public static final int MIN_RATING = 400;
    public static final int MAX_RATING = 3500;
    public static final int MIN_TIME_LIMIT_MS = 200;
    public static final int MAX_TIME_LIMIT_MS = 10_000;
    public static final int MIN_MEMORY_LIMIT_KB = 65_536;
    public static final int MAX_MEMORY_LIMIT_KB = 524_288;
    public static final int MIN_HINT_LEVEL = 1;
    public static final int MAX_HINT_LEVEL = 4;

    private static final Pattern TOPIC_CODE_PATTERN = Pattern.compile("^[a-z0-9_-]{2,64}$");
    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");
    private static final Pattern SOLUTION_CLASS_PATTERN =
            Pattern.compile("\\b(?:public\\s+)?class\\s+Solution\\b");
    private static final int MAX_SLUG_LENGTH = 100;
    private static final int MIN_SLUG_LENGTH = 3;

    public int defaultDifficultyRating(Difficulty difficulty) {
        return switch (difficulty) {
            case EASY -> 1000;
            case MEDIUM -> 1400;
            case HARD -> 1800;
        };
    }

    public int resolveDifficultyRating(Difficulty difficulty, Optional<Integer> explicitRating) {
        int rating = explicitRating.orElseGet(() -> defaultDifficultyRating(difficulty));
        if (rating < MIN_RATING || rating > MAX_RATING) {
            throw new DomainValidationException(
                    "INVALID_DIFFICULTY_RATING",
                    "Difficulty rating must be between " + MIN_RATING + " and " + MAX_RATING);
        }
        return rating;
    }

    public String normalizeTopicCode(String rawCode) {
        String code =
                requireNonBlank(rawCode, "INVALID_TOPIC_CODE", "Topic code is required")
                        .toLowerCase(Locale.ROOT);
        if (!TOPIC_CODE_PATTERN.matcher(code).matches()) {
            throw new DomainValidationException(
                    "INVALID_TOPIC_CODE", "Topic code must match ^[a-z0-9_-]{2,64}$");
        }
        return code;
    }

    public String normalizeSlug(String rawSlug) {
        String slug =
                requireNonBlank(rawSlug, "INVALID_SLUG", "Problem slug is required")
                        .toLowerCase(Locale.ROOT);
        if (slug.length() < MIN_SLUG_LENGTH
                || slug.length() > MAX_SLUG_LENGTH
                || !SLUG_PATTERN.matcher(slug).matches()) {
            throw new DomainValidationException(
                    "INVALID_SLUG", "Problem slug must be kebab-case (3-100 characters)");
        }
        return slug;
    }

    public List<String> validateConstraints(List<String> constraints) {
        if (constraints == null || constraints.isEmpty()) {
            throw new DomainValidationException(
                    "INVALID_CONSTRAINTS", "At least one constraint is required");
        }
        return constraints.stream()
                .map(c -> requireNonBlank(c, "INVALID_CONSTRAINTS", "Constraint cannot be blank"))
                .toList();
    }

    public void validateLimits(int timeLimitMs, int memoryLimitKb) {
        if (timeLimitMs < MIN_TIME_LIMIT_MS || timeLimitMs > MAX_TIME_LIMIT_MS) {
            throw new DomainValidationException(
                    "INVALID_TIME_LIMIT",
                    "Time limit must be between "
                            + MIN_TIME_LIMIT_MS
                            + " and "
                            + MAX_TIME_LIMIT_MS);
        }
        if (memoryLimitKb < MIN_MEMORY_LIMIT_KB || memoryLimitKb > MAX_MEMORY_LIMIT_KB) {
            throw new DomainValidationException(
                    "INVALID_MEMORY_LIMIT",
                    "Memory limit must be between "
                            + MIN_MEMORY_LIMIT_KB
                            + " and "
                            + MAX_MEMORY_LIMIT_KB);
        }
    }

    public void validateStarterCode(String starterCode) {
        String value =
                requireNonBlank(starterCode, "INVALID_STARTER_CODE", "Starter code is required");
        if (!SOLUTION_CLASS_PATTERN.matcher(value).find()) {
            throw new DomainValidationException(
                    "INVALID_STARTER_CODE", "Starter code must declare 'class Solution'");
        }
    }

    public List<String> normalizeTopicCodes(List<String> topicCodes) {
        if (topicCodes == null || topicCodes.isEmpty()) {
            throw new DomainValidationException(
                    "INVALID_TOPICS", "At least one topic code is required");
        }
        return topicCodes.stream().map(this::normalizeTopicCode).distinct().toList();
    }

    public void validateHintBatch(List<UpsertHintCommand> hints) {
        if (hints == null || hints.isEmpty()) {
            throw new DomainValidationException("INVALID_HINTS", "At least one hint is required");
        }
        Set<Integer> seen = new HashSet<>();
        for (UpsertHintCommand hint : hints) {
            validateSingleHint(hint, seen);
        }
    }

    public void validateSortOrder(int sortOrder) {
        if (sortOrder < 1) {
            throw new DomainValidationException(
                    "INVALID_SORT_ORDER", "Test case sort order must be >= 1");
        }
    }

    public String requireNonBlank(String value, String errorCode, String message) {
        if (value == null || value.isBlank()) {
            throw new DomainValidationException(errorCode, message);
        }
        return value.trim();
    }

    private void validateSingleHint(UpsertHintCommand hint, Set<Integer> seen) {
        if (hint.hintLevel() < MIN_HINT_LEVEL || hint.hintLevel() > MAX_HINT_LEVEL) {
            throw new DomainValidationException(
                    "INVALID_HINT_LEVEL", "Hint level must be strictly between 1 and 4");
        }
        if (!seen.add(hint.hintLevel())) {
            throw new DomainValidationException(
                    "DUPLICATE_HINT_LEVEL", "Duplicate hint level in request: " + hint.hintLevel());
        }
        requireNonBlank(hint.contentMd(), "INVALID_HINT_CONTENT", "Hint content cannot be blank");
    }
}
