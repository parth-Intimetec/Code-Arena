package com.codearena.execution.sandbox;

import java.nio.file.Path;

public record SandboxExecutionConfig(
        Path workspaceRoot, int compileTimeoutMs, int localStartupBufferMs, int maxOutputBytes) {

    public static final int DEFAULT_COMPILE_TIMEOUT_MS = 10_000;
    public static final int DEFAULT_LOCAL_STARTUP_BUFFER_MS = 1_500;
    public static final int DEFAULT_MAX_OUTPUT_BYTES = 65_536;

    public static SandboxExecutionConfig defaults() {
        Path root = Path.of(System.getProperty("java.io.tmpdir"), "codearena-sandbox");
        return new SandboxExecutionConfig(
                root,
                DEFAULT_COMPILE_TIMEOUT_MS,
                DEFAULT_LOCAL_STARTUP_BUFFER_MS,
                DEFAULT_MAX_OUTPUT_BYTES);
    }
}
