package com.codearena.contracts.problem;

public record TestCaseAuthorResponse(
        long id,
        TestCaseVisibility visibility,
        String input,
        String expectedOutput,
        int sortOrder,
        boolean active) {}
