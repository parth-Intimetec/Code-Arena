package com.codearena.backend.seed;

import com.codearena.contracts.problem.TestCaseVisibility;

record TestCaseSeedRecord(
        TestCaseVisibility visibility, String input, String expectedOutput, int sortOrder) {}
