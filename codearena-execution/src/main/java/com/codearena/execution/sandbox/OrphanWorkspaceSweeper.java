package com.codearena.execution.sandbox;

import com.codearena.domain.port.ClockPort;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class OrphanWorkspaceSweeper {

    private static final Logger LOG = LoggerFactory.getLogger(OrphanWorkspaceSweeper.class);

    private final Path workspaceRoot;
    private final Duration maxAge;
    private final ClockPort clockPort;

    public OrphanWorkspaceSweeper(Path workspaceRoot, Duration maxAge, ClockPort clockPort) {
        this.workspaceRoot = workspaceRoot;
        this.maxAge = maxAge;
        this.clockPort = clockPort;
    }

    public int sweep() {
        if (!Files.exists(workspaceRoot)) {
            return 0;
        }
        Instant cutoff = clockPort.now().minus(maxAge);
        try (Stream<Path> children = Files.list(workspaceRoot)) {
            return children.filter(Files::isDirectory)
                    .filter(dir -> isOlderThan(dir, cutoff))
                    .mapToInt(this::deleteAndCount)
                    .sum();
        } catch (IOException ex) {
            LOG.warn("Failed to sweep sandbox root {}: {}", workspaceRoot, ex.getMessage());
            return 0;
        }
    }

    private boolean isOlderThan(Path directory, Instant cutoff) {
        try {
            return Files.getLastModifiedTime(directory).toInstant().isBefore(cutoff);
        } catch (IOException ex) {
            return false;
        }
    }

    private int deleteAndCount(Path directory) {
        WorkspaceCleaner.deleteRecursively(directory);
        return 1;
    }
}
