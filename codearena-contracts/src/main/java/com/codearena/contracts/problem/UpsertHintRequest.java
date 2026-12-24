package com.codearena.contracts.problem;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record UpsertHintRequest(
        @Min(value = 1, message = "Hint level must be between 1 and 4")
                @Max(value = 4, message = "Hint level must be between 1 and 4")
                int hintLevel,
        @NotBlank(message = "Hint content is required") String contentMd) {}
