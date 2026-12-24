package com.codearena.execution.sandbox;

import static org.assertj.core.api.Assertions.assertThat;

import com.codearena.domain.port.ClockPort;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OrphanWorkspaceSweeperTest {

    private static final Instant NOW = Instant.parse("2026-12-23T12:00:00Z");
    private static final ClockPort FIXED_CLOCK = () -> NOW;

    @TempDir Path tempDir;

    @Test
    void returnsZeroWhenWorkspaceRootDoesNotExist() {
        Path missingRoot = tempDir.resolve("does-not-exist");
        OrphanWorkspaceSweeper sweeper =
                new OrphanWorkspaceSweeper(missingRoot, Duration.ofMinutes(5), FIXED_CLOCK);

        assertThat(sweeper.sweep()).isZero();
    }

    @Test
    void deletesOnlyDirectoriesOlderThanMaxAge() throws IOException {
        Path staleDir = createWorkspaceWithAge("stale-run", Duration.ofMinutes(10));
        Path freshDir = createWorkspaceWithAge("fresh-run", Duration.ofMinutes(1));
        Path strayFile = Files.writeString(tempDir.resolve("keep.txt"), "note");
        OrphanWorkspaceSweeper sweeper =
                new OrphanWorkspaceSweeper(tempDir, Duration.ofMinutes(5), FIXED_CLOCK);

        int removed = sweeper.sweep();

        assertThat(removed).isEqualTo(1);
        assertThat(staleDir).doesNotExist();
        assertThat(freshDir).exists();
        assertThat(strayFile).exists();
    }

    private Path createWorkspaceWithAge(String name, Duration age) throws IOException {
        Path dir = Files.createDirectory(tempDir.resolve(name));
        Files.writeString(dir.resolve("Solution.java"), "public class Solution {}");
        Files.setLastModifiedTime(dir, FileTime.from(NOW.minus(age)));
        return dir;
    }
}
