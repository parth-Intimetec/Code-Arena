package com.codearena.contracts.learning;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record NextHintRequest(
        @Min(value = 0, message = "Current hint level must be between 0 and 3")
                @Max(value = 3, message = "Current hint level must be between 0 and 3")
                int currentHintLevel,
        @Size(max = 1000, message = "Attempt summary must not exceed 1000 characters")
                String userAttemptSummary) {}
