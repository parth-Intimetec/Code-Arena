package com.codearena.contracts.problem;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CreateTestCaseRequest(
        @NotNull(message = "Visibility is required") TestCaseVisibility visibility,
        @NotNull(message = "Input is required") String input,
        @NotNull(message = "Expected output is required") String expectedOutput,
        @Min(value = 1, message = "Sort order must be >= 1") int sortOrder) {}
