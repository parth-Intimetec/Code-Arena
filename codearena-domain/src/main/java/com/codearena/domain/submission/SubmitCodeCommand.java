package com.codearena.domain.submission;

import com.codearena.contracts.submission.ProgrammingLanguage;

public record SubmitCodeCommand(
        long problemId, ProgrammingLanguage language, String fileName, String sourceCode) {}
