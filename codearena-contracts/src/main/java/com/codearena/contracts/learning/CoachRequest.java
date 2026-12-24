package com.codearena.contracts.learning;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CoachRequest(
        @NotNull(message = "Coach mode is required") CoachMode mode,
        @Size(max = 1000, message = "Message must not exceed 1000 characters") String userMessage,
        @Min(value = 1, message = "Hint level must be between 1 and 4")
                @Max(value = 4, message = "Hint level must be between 1 and 4")
                Integer hintLevel) {}
