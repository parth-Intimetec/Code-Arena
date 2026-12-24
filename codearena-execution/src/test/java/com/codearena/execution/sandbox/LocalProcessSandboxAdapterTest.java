package com.codearena.execution.sandbox;

import static org.assertj.core.api.Assertions.assertThat;

import com.codearena.contracts.problem.ComparisonPolicy;
import com.codearena.contracts.problem.TestCaseVisibility;
import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.domain.problem.TestCase;
import com.codearena.domain.submission.ExecutionOutcome;
import com.codearena.domain.submission.ExecutionRequest;
import com.codearena.execution.security.ForbiddenApiSecurityScanner;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalProcessSandboxAdapterTest {

    @TempDir Path tempDir;

    private LocalProcessSandboxAdapter adapter;

    @BeforeEach
    void setUp() {
        SandboxExecutionConfig config = new SandboxExecutionConfig(tempDir, 10_000, 1_500, 65_536);
        adapter = new LocalProcessSandboxAdapter(config, new ForbiddenApiSecurityScanner());
    }

    @Test
    void executesMethodOnlySolutionViaHiddenDriverAndCleansWorkspace() throws IOException {
        String solution = "class Solution { int add(int a, int b) { return a + b; } }";
        String driver =
                "import java.util.Scanner;"
                        + " public class Main { public static void main(String[] args) {"
                        + " Scanner sc = new Scanner(System.in);"
                        + " System.out.println(new Solution().add(sc.nextInt(), sc.nextInt())); } }";
        List<TestCase> cases =
                List.of(new TestCase(1L, 1L, TestCaseVisibility.SAMPLE, "7 8\n", "15", 1, true));
        ExecutionRequest req =
                new ExecutionRequest(
                        2L,
                        "Solution.java",
                        solution,
                        2000,
                        262_144,
                        ComparisonPolicy.TRIMMED_LINES,
                        cases,
                        Optional.of(driver));
        ExecutionOutcome outcome = adapter.execute(req);
        assertThat(outcome.finalStatus()).isEqualTo(SubmissionStatus.ACCEPTED);
        assertThat(outcome.passedTestCases()).isEqualTo(1);
        assertWorkspaceEmpty();
    }

    @Test
    void executesAcceptedSolutionAndCleansWorkspace() throws IOException {
        // Given
        String code =
                """
                import java.util.Scanner;
                public class Solution {
                    public static void main(String[] args) {
                        Scanner sc = new Scanner(System.in);
                        System.out.println(sc.nextInt() + sc.nextInt());
                    }
                }
                """;
        List<TestCase> cases =
                List.of(
                        new TestCase(1L, 1L, TestCaseVisibility.SAMPLE, "2 3\n", "5", 1, true),
                        new TestCase(2L, 1L, TestCaseVisibility.HIDDEN, "10 20\n", "30", 2, true));

        // When
        ExecutionOutcome outcome = adapter.execute(request(code, 2000, 262_144, cases));

        // Then
        assertThat(outcome.finalStatus()).isEqualTo(SubmissionStatus.ACCEPTED);
        assertThat(outcome.passedTestCases()).isEqualTo(2);
        assertWorkspaceEmpty();
    }

    @Test
    void reportsWrongAnswerCompilationErrorAndRuntimeError() throws IOException {
        // Given
        List<TestCase> cases =
                List.of(new TestCase(1L, 1L, TestCaseVisibility.SAMPLE, "", "42", 1, true));
        String wrong =
                "public class Solution { public static void main(String[] a) { System.out.println(99); } }";
        String syntaxErr = "public class Solution { public static void main(String[] a) { }";
        String crash =
                "public class Solution { public static void main(String[] a) {"
                        + " throw new RuntimeException(\"boom\"); } }";

        // When / Then
        assertThat(adapter.execute(request(wrong, 2000, 262_144, cases)).finalStatus())
                .isEqualTo(SubmissionStatus.WRONG_ANSWER);
        assertThat(adapter.execute(request(syntaxErr, 2000, 262_144, cases)).finalStatus())
                .isEqualTo(SubmissionStatus.COMPILATION_ERROR);
        assertThat(adapter.execute(request(crash, 2000, 262_144, cases)).finalStatus())
                .isEqualTo(SubmissionStatus.RUNTIME_ERROR);
        assertWorkspaceEmpty();
    }

    @Test
    void killsInfiniteLoopOnTimeoutAndDeletesWorkspace() throws IOException {
        // Given
        String infiniteLoop =
                "public class Solution { public static void main(String[] a) { while (true) {} } }";
        List<TestCase> cases =
                List.of(new TestCase(1L, 1L, TestCaseVisibility.SAMPLE, "", "", 1, true));

        // When
        ExecutionOutcome outcome = adapter.execute(request(infiniteLoop, 300, 262_144, cases));

        // Then
        assertThat(outcome.finalStatus()).isEqualTo(SubmissionStatus.TIME_LIMIT_EXCEEDED);
        assertWorkspaceEmpty();
    }

    @Test
    void detectsMemoryLimitExceededAndCleansWorkspace() throws IOException {
        // Given
        String memoryHog =
                "public class Solution { public static void main(String[] a) {"
                        + " byte[] b = new byte[300 * 1024 * 1024];"
                        + " System.out.println(b.length); } }";
        List<TestCase> cases =
                List.of(new TestCase(1L, 1L, TestCaseVisibility.SAMPLE, "", "", 1, true));

        // When
        ExecutionOutcome outcome = adapter.execute(request(memoryHog, 2000, 131_072, cases));

        // Then
        assertThat(outcome.finalStatus()).isEqualTo(SubmissionStatus.MEMORY_LIMIT_EXCEEDED);
        assertWorkspaceEmpty();
    }

    @Test
    void sanitizedEnvironmentStripsParentSecretsAndRedirectsTemp() {
        Map<String, String> parent =
                Map.of(
                        "GEMINI_API_KEY", "secret",
                        "DB_PASSWORD", "pw",
                        "JWT_SECRET", "jwt",
                        "SystemRoot", "C:\\Windows");

        Map<String, String> result =
                LocalProcessSandboxAdapter.buildSanitizedEnvironment(tempDir, parent);

        assertThat(result)
                .doesNotContainKeys("GEMINI_API_KEY", "DB_PASSWORD", "JWT_SECRET")
                .containsEntry("SystemRoot", "C:\\Windows")
                .containsEntry("TEMP", tempDir.toString())
                .containsEntry("TMP", tempDir.toString());
    }

    @Test
    void childProcessCannotSeeParentSecrets() throws IOException {
        String solution = "class Solution { int ok() { return 1; } }";
        String driver =
                "import java.util.Locale; public class Main { public static void main(String[] a) {"
                        + " boolean leaked = System.getenv().keySet().stream()"
                        + " .map(k -> k.toUpperCase(Locale.ROOT))"
                        + " .anyMatch(k -> k.contains(\"SECRET\") || k.contains(\"PASSWORD\")"
                        + " || k.contains(\"API_KEY\") || k.contains(\"JWT\"));"
                        + " System.out.println(leaked ? \"LEAKED\" : \"CLEAN\"); } }";
        List<TestCase> cases =
                List.of(new TestCase(1L, 1L, TestCaseVisibility.SAMPLE, "", "CLEAN", 1, true));
        ExecutionRequest req =
                new ExecutionRequest(
                        9L,
                        "Solution.java",
                        solution,
                        2000,
                        262_144,
                        ComparisonPolicy.TRIMMED_LINES,
                        cases,
                        Optional.of(driver));
        assertThat(adapter.execute(req).finalStatus()).isEqualTo(SubmissionStatus.ACCEPTED);
        assertWorkspaceEmpty();
    }

    private ExecutionRequest request(
            String source, int timeLimitMs, int memoryLimitKb, List<TestCase> cases) {
        return new ExecutionRequest(
                1L,
                "Solution.java",
                source,
                timeLimitMs,
                memoryLimitKb,
                ComparisonPolicy.TRIMMED_LINES,
                cases,
                Optional.empty());
    }

    private void assertWorkspaceEmpty() throws IOException {
        try (Stream<Path> entries = Files.list(tempDir)) {
            assertThat(entries.toList()).isEmpty();
        }
    }
}
