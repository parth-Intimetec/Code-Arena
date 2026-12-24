package com.codearena.domain.problem;

public record StarterFile(long problemId, String slug, String fileName, String starterCode) {

    public static final String DEFAULT_FILE_NAME = "Solution.java";
}
