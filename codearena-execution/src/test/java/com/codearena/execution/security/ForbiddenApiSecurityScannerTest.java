package com.codearena.execution.security;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.domain.exception.UnsafeCodeSubmissionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ForbiddenApiSecurityScannerTest {

    private final ForbiddenApiSecurityScanner scanner = new ForbiddenApiSecurityScanner();

    @Test
    void allowsStandardCompetitiveProgrammingImportsAndApis() {
        // Given
        String safeCode =
                """
                import java.io.BufferedReader;
                import java.io.InputStreamReader;
                import java.util.*;

                public class Solution {
                    public static void main(String[] args) throws Exception {
                        BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
                        Map<Integer, Integer> map = new HashMap<>();
                        int[] vals = new int[]{3, 1, 2};
                        Arrays.sort(vals);
                        System.out.println(Math.max(vals[0], vals[2]) + map.size() + br.hashCode());
                    }
                }
                """;

        // When / Then
        assertThatCode(() -> scanner.scanOrThrow(safeCode)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "public class Solution { void f() { new ProcessBuilder(\"ls\"); } }",
                "public class Solution { void f() { Runtime.getRuntime(); } }",
                "import java.net.Socket; public class Solution {}",
                "import java.nio.file.Files; public class Solution {}",
                "public class Solution { void f() { new java.io.File(\"a\"); } }",
                "public class Solution { void f() { System.exit(0); } }",
                "public class Solution { String f() { return System.getenv(\"GEMINI_API_KEY\"); } }",
                "public class Solution { void f() { java.lang.System.getenv(); } }",
                "public class Solution { String f() { return System.getProperty(\"user.home\"); } }",
                "public class Solution { void f() { new Thread().start(); } }",
                "public class Solution { void f() { java.util.concurrent.Executors.newFixedThreadPool(1); } }",
                "public class Solution { void f() throws Exception { Class.forName(\"x\"); } }",
                "public class Solution { void f() throws Exception { "
                        + "java.lang.Runtime.getRuntime().exec(\"whoami\"); } }",
                "public class Solution { void f() { java.lang.System.exit(0); } }",
                "public class Solution { void f() { java.io.File.listRoots(); } }",
                "public class Solution { void f() { "
                        + "java.util.concurrent.CompletableFuture.runAsync(() -> {}); } }",
                "import sun.misc.Unsafe; public class Solution {}"
            })
    void rejectsForbiddenApis(String unsafeCode) {
        // Given / When / Then
        assertThatThrownBy(() -> scanner.scanOrThrow(unsafeCode))
                .isInstanceOf(UnsafeCodeSubmissionException.class);
    }

    @Test
    void allowsSyntaxErrorWithoutUnsafeTokensSoCompilerReportsError() {
        // Given
        String brokenSyntax =
                "public class Solution { public static void main(String[] args) { int x = ; } }";

        // When / Then
        assertThatCode(() -> scanner.scanOrThrow(brokenSyntax)).doesNotThrowAnyException();
    }
}
