package com.codearena.contracts.submission;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateSubmissionRequest(
        @NotNull(message = "Problem ID is required") Long problemId,
        @NotNull(message = "Language is required") ProgrammingLanguage language,
        @NotBlank(message = "File name is required") String fileName,
        @NotBlank(message = "Source code is required") String sourceCode) {}
