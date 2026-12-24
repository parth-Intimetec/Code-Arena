package com.codearena.contracts.problem;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateProblemRequest(
        @NotBlank(message = "Slug is required")
                @Size(min = 3, max = 100, message = "Slug must be 3 to 100 characters")
                @Pattern(regexp = "^[a-z0-9]+(?:-[a-z0-9]+)*$", message = "Slug must be kebab-case")
                String slug,
        @NotBlank(message = "Title is required")
                @Size(max = 140, message = "Title must not exceed 140 characters")
                String title,
        @NotNull(message = "Difficulty is required") Difficulty difficulty,
        @Min(value = 400, message = "Difficulty rating must be >= 400")
                @Max(value = 3500, message = "Difficulty rating must be <= 3500")
                Integer difficultyRating,
        @NotBlank(message = "Description is required") String descriptionMd,
        @NotEmpty(message = "At least one constraint is required") List<String> constraints,
        @NotBlank(message = "Starter code is required") String starterCode,
        @Min(value = 200, message = "Time limit must be >= 200 ms")
                @Max(value = 10000, message = "Time limit must be <= 10000 ms")
                int timeLimitMs,
        @Min(value = 65536, message = "Memory limit must be >= 65536 KB")
                @Max(value = 524288, message = "Memory limit must be <= 524288 KB")
                int memoryLimitKb,
        @NotNull(message = "Comparison policy is required") ComparisonPolicy comparisonPolicy,
        @NotEmpty(message = "At least one topic code is required") List<String> topicCodes,
        String driverCode) {}
