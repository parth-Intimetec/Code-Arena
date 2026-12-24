package com.codearena.execution.sandbox;

import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.contracts.submission.TestCaseVerdict;
import com.codearena.domain.port.CodeExecutionPort;
import com.codearena.domain.port.CodeSecurityScannerPort;
import com.codearena.domain.problem.TestCase;
import com.codearena.domain.submission.ExecutionOutcome;
import com.codearena.domain.submission.ExecutionRequest;
import com.codearena.domain.submission.TestCaseExecutionResult;
import com.codearena.execution.comparator.OutputComparator;
import com.codearena.execution.comparator.OutputComparatorFactory;
import com.codearena.execution.sandbox.BoundedStreamCapture.CaptureResult;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class LocalProcessSandboxAdapter implements CodeExecutionPort {

    private static final Logger LOG = LoggerFactory.getLogger(LocalProcessSandboxAdapter.class);
    private static final Pattern MAIN_METHOD_PATTERN =
            Pattern.compile("\\bpublic\\s+static\\s+void\\s+main\\s*\\(");
    private static final String DRIVER_FILE_NAME = "Main.java";
    private static final List<String> SAFE_ENV_KEYS =
            List.of("SystemRoot", "WINDIR", "COMSPEC", "OS", "PATHEXT");
    private static final int MAX_EXCERPT_CHARS = 1024;
    private static final int MIN_HEAP_MB = 32;
    private static final long NANOS_PER_MS = 1_000_000L;

    private final SandboxExecutionConfig config;
    private final CodeSecurityScannerPort securityScanner;
    private final String javacExecutable;
    private final String javaExecutable;

    public LocalProcessSandboxAdapter(
            SandboxExecutionConfig config, CodeSecurityScannerPort securityScanner) {
        this.config = config;
        this.securityScanner = securityScanner;
        this.javacExecutable = resolveJdkBinary("javac");
        this.javaExecutable = resolveJdkBinary("java");
    }

    @Override
    public ExecutionOutcome execute(ExecutionRequest request) {
        securityScanner.scanOrThrow(request.sourceCode());
        Path workspace = createWorkspace();
        try {
            return compileAndRun(workspace, request);
        } finally {
            WorkspaceCleaner.deleteRecursively(workspace);
        }
    }

    private ExecutionOutcome compileAndRun(Path workspace, ExecutionRequest request) {
        Path sourceFile = workspace.resolve(request.fileName());
        writeSource(sourceFile, request.sourceCode());
        boolean withDriver = usesHiddenDriver(request);
        List<Path> filesToCompile = prepareSources(workspace, sourceFile, request, withDriver);
        Optional<String> compileError = compileSources(workspace, filesToCompile);
        if (compileError.isPresent()) {
            return compilationFailure(compileError.get());
        }
        String entryClass = withDriver ? "Main" : "Solution";
        return runAllTestCases(workspace, request, entryClass);
    }

    private boolean usesHiddenDriver(ExecutionRequest request) {
        return request.driverCode().filter(code -> !code.isBlank()).isPresent()
                && !MAIN_METHOD_PATTERN.matcher(request.sourceCode()).find();
    }

    private List<Path> prepareSources(
            Path workspace, Path sourceFile, ExecutionRequest request, boolean withDriver) {
        if (!withDriver) {
            return List.of(sourceFile);
        }
        Path driverFile = workspace.resolve(DRIVER_FILE_NAME);
        writeSource(driverFile, request.driverCode().get());
        return List.of(sourceFile, driverFile);
    }

    private Optional<String> compileSources(Path workspace, List<Path> sourceFiles) {
        List<String> command = new ArrayList<>();
        command.add(javacExecutable);
        command.add("-encoding");
        command.add("UTF-8");
        command.add("-d");
        command.add(workspace.toString());
        sourceFiles.forEach(file -> command.add(file.toString()));
        ProcessResult result = runProcess(command, workspace, "", config.compileTimeoutMs());
        if (result.timedOut()) {
            return Optional.of("Compilation timed out after " + config.compileTimeoutMs() + " ms");
        }
        if (result.exitCode() != 0) {
            String message = result.stderr().isBlank() ? result.stdout() : result.stderr();
            return Optional.of(message);
        }
        return Optional.empty();
    }

    private ExecutionOutcome runAllTestCases(
            Path workspace, ExecutionRequest request, String entryClass) {
        List<TestCase> ordered =
                request.testCases().stream()
                        .sorted(Comparator.comparingInt(TestCase::sortOrder))
                        .toList();
        RunTarget target =
                new RunTarget(
                        entryClass, OutputComparatorFactory.forPolicy(request.comparisonPolicy()));
        List<TestCaseExecutionResult> results = new ArrayList<>(ordered.size());
        for (TestCase testCase : ordered) {
            results.add(runSingleTestCase(workspace, request, testCase, target));
        }
        return aggregateOutcome(results);
    }

    private TestCaseExecutionResult runSingleTestCase(
            Path workspace, ExecutionRequest request, TestCase testCase, RunTarget target) {
        int heapMb = Math.max(MIN_HEAP_MB, request.memoryLimitKb() / 1024);
        int timeoutMs = request.timeLimitMs() + config.localStartupBufferMs();
        List<String> command =
                List.of(
                        javaExecutable,
                        "-Xmx" + heapMb + "m",
                        "-Xms16m",
                        "-XX:+ExitOnOutOfMemoryError",
                        "-Dfile.encoding=UTF-8",
                        "-cp",
                        workspace.toString(),
                        target.entryClass());
        ProcessResult run = runProcess(command, workspace, testCase.input(), timeoutMs);
        TestCaseVerdict verdict =
                classifyVerdict(run, testCase.expectedOutput(), target.comparator());
        Optional<String> excerpt = buildExcerpt(run);
        return new TestCaseExecutionResult(testCase.id(), verdict, run.elapsedMs(), 0, excerpt);
    }

    private record RunTarget(String entryClass, OutputComparator comparator) {}

    private TestCaseVerdict classifyVerdict(
            ProcessResult run, String expectedOutput, OutputComparator comparator) {
        if (run.timedOut()) {
            return TestCaseVerdict.TIME_LIMIT_EXCEEDED;
        }
        if (run.exitCode() != 0) {
            return isOutOfMemory(run)
                    ? TestCaseVerdict.MEMORY_LIMIT_EXCEEDED
                    : TestCaseVerdict.RUNTIME_ERROR;
        }
        if (run.stdoutTruncated()) {
            return TestCaseVerdict.WRONG_ANSWER;
        }
        return comparator.matches(expectedOutput, run.stdout())
                ? TestCaseVerdict.PASSED
                : TestCaseVerdict.WRONG_ANSWER;
    }

    private boolean isOutOfMemory(ProcessResult run) {
        String combined = run.stderr() + "\n" + run.stdout();
        return combined.contains("OutOfMemoryError") || combined.contains("Java heap space");
    }

    private ExecutionOutcome aggregateOutcome(List<TestCaseExecutionResult> results) {
        int passed = 0;
        int maxTimeMs = 0;
        int maxMemoryKb = 0;
        SubmissionStatus status = SubmissionStatus.ACCEPTED;
        for (TestCaseExecutionResult r : results) {
            maxTimeMs = Math.max(maxTimeMs, r.executionTimeMs());
            maxMemoryKb = Math.max(maxMemoryKb, r.memoryUsedKb());
            if (r.verdict() == TestCaseVerdict.PASSED) {
                passed++;
            } else if (status == SubmissionStatus.ACCEPTED) {
                status = toSubmissionStatus(r.verdict());
            }
        }
        return new ExecutionOutcome(
                status, passed, results.size(), maxTimeMs, maxMemoryKb, Optional.empty(), results);
    }

    private SubmissionStatus toSubmissionStatus(TestCaseVerdict verdict) {
        return switch (verdict) {
            case PASSED -> SubmissionStatus.ACCEPTED;
            case WRONG_ANSWER -> SubmissionStatus.WRONG_ANSWER;
            case RUNTIME_ERROR -> SubmissionStatus.RUNTIME_ERROR;
            case TIME_LIMIT_EXCEEDED -> SubmissionStatus.TIME_LIMIT_EXCEEDED;
            case MEMORY_LIMIT_EXCEEDED -> SubmissionStatus.MEMORY_LIMIT_EXCEEDED;
        };
    }

    private ProcessResult runProcess(
            List<String> command, Path workingDir, String stdinData, int timeoutMs) {
        long startNanos = System.nanoTime();
        Process process = startProcess(command, workingDir);
        CompletableFuture<CaptureResult> stdoutFuture =
                BoundedStreamCapture.captureAsync(
                        process.getInputStream(), config.maxOutputBytes());
        CompletableFuture<CaptureResult> stderrFuture =
                BoundedStreamCapture.captureAsync(
                        process.getErrorStream(), config.maxOutputBytes());
        writeStdinQuietly(process.getOutputStream(), stdinData);
        boolean finished = awaitProcess(process, timeoutMs);
        if (!finished) {
            killProcessTree(process);
        }
        int elapsedMs = (int) ((System.nanoTime() - startNanos) / NANOS_PER_MS);
        CaptureResult out = stdoutFuture.join();
        CaptureResult err = stderrFuture.join();
        int exitCode = finished ? process.exitValue() : -1;
        return new ProcessResult(
                exitCode, !finished, elapsedMs, out.text(), err.text(), out.truncated());
    }

    private Process startProcess(List<String> command, Path workingDir) {
        try {
            ProcessBuilder builder = new ProcessBuilder(command).directory(workingDir.toFile());
            builder.environment().clear();
            builder.environment().putAll(buildSanitizedEnvironment(workingDir, System.getenv()));
            return builder.start();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to start sandbox process", ex);
        }
    }

    static Map<String, String> buildSanitizedEnvironment(
            Path workingDir, Map<String, String> parentEnv) {
        Map<String, String> sanitized = new HashMap<>();
        for (String key : SAFE_ENV_KEYS) {
            String value = parentEnv.get(key);
            if (value != null) {
                sanitized.put(key, value);
            }
        }
        String tempPath = workingDir.toString();
        sanitized.put("TEMP", tempPath);
        sanitized.put("TMP", tempPath);
        return sanitized;
    }

    private void writeStdinQuietly(OutputStream stdin, String inputContent) {
        try (OutputStream stream = stdin) {
            if (!inputContent.isEmpty()) {
                stream.write(inputContent.getBytes(StandardCharsets.UTF_8));
                stream.flush();
            }
        } catch (IOException ex) {
            LOG.debug("Sandbox process closed stdin early: {}", ex.getMessage());
        }
    }

    private boolean awaitProcess(Process process, int timeoutMs) {
        try {
            return process.waitFor(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private void killProcessTree(Process process) {
        process.descendants().forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
        try {
            process.waitFor(2, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private Path createWorkspace() {
        try {
            Files.createDirectories(config.workspaceRoot());
            return Files.createDirectories(
                    config.workspaceRoot().resolve(UUID.randomUUID().toString()));
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to create sandbox workspace", ex);
        }
    }

    private void writeSource(Path sourceFile, String sourceCode) {
        try {
            Files.writeString(sourceFile, sourceCode, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to write submitted source file", ex);
        }
    }

    private String resolveJdkBinary(String toolName) {
        Path binDir = Path.of(System.getProperty("java.home"), "bin");
        Path windowsBinary = binDir.resolve(toolName + ".exe");
        if (Files.isExecutable(windowsBinary)) {
            return windowsBinary.toString();
        }
        return binDir.resolve(toolName).toString();
    }

    private Optional<String> buildExcerpt(ProcessResult run) {
        String source = run.stdout().isEmpty() ? run.stderr() : run.stdout();
        if (source.isEmpty()) {
            return Optional.empty();
        }
        String clipped =
                source.length() > MAX_EXCERPT_CHARS
                        ? source.substring(0, MAX_EXCERPT_CHARS)
                        : source;
        return Optional.of(clipped);
    }

    private ExecutionOutcome compilationFailure(String message) {
        return new ExecutionOutcome(
                SubmissionStatus.COMPILATION_ERROR, 0, 0, 0, 0, Optional.of(message), List.of());
    }

    private record ProcessResult(
            int exitCode,
            boolean timedOut,
            int elapsedMs,
            String stdout,
            String stderr,
            boolean stdoutTruncated) {}
}
