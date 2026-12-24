package com.codearena.domain.submission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.domain.exception.DomainValidationException;
import org.junit.jupiter.api.Test;

class SubmissionValidationPolicyTest {

    private static final String VALID_SOURCE =
            "public class Solution { public static void main(String[] args) {} }";

    private final SubmissionValidationPolicy policy = new SubmissionValidationPolicy();

    @Test
    void acceptsValidSolutionFileNameAndSourceCodeWithDeterministicHash() {
        // Given / When
        String name = policy.validateFileName("Solution.java");
        String code = policy.validateSourceCode(VALID_SOURCE);
        String methodOnly =
                policy.validateSourceCode(
                        "class Solution { int add(int a, int b) { return a + b; } }");
        String hashA = policy.computeSha256(code);
        String hashB = policy.computeSha256(code);

        // Then
        assertThat(name).isEqualTo("Solution.java");
        assertThat(methodOnly).contains("class Solution");
        assertThat(hashA).hasSize(64).isEqualTo(hashB);
    }

    @Test
    void rejectsPathTraversalWrongExtensionAndWrongClassFileName() {
        // Given / When / Then
        assertThatThrownBy(() -> policy.validateFileName("../../Hack.java"))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.validateFileName("dir/Solution.java"))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.validateFileName("Solution.txt"))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.validateFileName("Other.java"))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.validateFileName("Solution.java\0.txt"))
                .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void rejectsBlankOversizedNullByteOrMissingSolutionClass() {
        // Given
        String oversized = VALID_SOURCE + " ".repeat(SubmissionValidationPolicy.MAX_SOURCE_BYTES);

        // When / Then
        assertThatThrownBy(() -> policy.validateSourceCode("   "))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.validateSourceCode(oversized))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.validateSourceCode("public class Main {}"))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> policy.validateSourceCode(VALID_SOURCE + "\0"))
                .isInstanceOf(DomainValidationException.class);
    }
}
