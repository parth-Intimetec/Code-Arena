package com.codearena.domain.learning;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CodeLeakGuardPolicyTest {

    private final CodeLeakGuardPolicy guard = new CodeLeakGuardPolicy();

    @Test
    void blocksFencedCodeAndJavaBoilerplateAtLevelsOneToThree() {
        // Given
        String withFence = "Try a map.\n```java\npublic class Solution {}\n```";
        String withBoilerplate =
                "Here: public class Solution { public static void main(String[] a) {} }";

        // When / Then
        for (int level = 1; level <= 3; level++) {
            assertThat(guard.containsBlockedCode(withFence, level)).isTrue();
            assertThat(guard.sanitize(withFence, level))
                    .doesNotContain("```")
                    .doesNotContain("public class Solution")
                    .contains("withheld");
            assertThat(guard.sanitize(withBoilerplate, level))
                    .doesNotContain("public static void main")
                    .contains("withheld");
        }
    }

    @Test
    void allowsProseAtLevelsOneToThreeAndOutlineAtLevelFour() {
        // Given
        String prose = "Consider tracking the earliest seen index for each value.";
        String levelFour = "Outline:\n```text\nfor each element check complement\n```";

        // When / Then
        assertThat(guard.sanitize(prose, 2)).isEqualTo(prose);
        assertThat(guard.containsBlockedCode(prose, 2)).isFalse();
        assertThat(guard.sanitize(levelFour, 4)).isEqualTo(levelFour);
    }

    @Test
    void blocksUnclosedFencesAndPackagePrivateSolutionClassAtLevelsOneToThree() {
        String unclosedFence = "Hint:\n```java\nint x = 1;";
        String packagePrivate = "class Solution { int a; }";

        assertThat(guard.containsBlockedCode(unclosedFence, 1)).isTrue();
        assertThat(guard.sanitize(unclosedFence, 1)).doesNotContain("```").contains("withheld");
        assertThat(guard.containsBlockedCode(packagePrivate, 2)).isTrue();
        assertThat(guard.sanitize(packagePrivate, 2))
                .doesNotContain("class Solution")
                .contains("withheld");
    }
}
