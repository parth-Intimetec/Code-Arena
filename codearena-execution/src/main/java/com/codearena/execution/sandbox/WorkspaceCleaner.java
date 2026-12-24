package com.codearena.execution.sandbox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class WorkspaceCleaner {

    private static final Logger LOG = LoggerFactory.getLogger(WorkspaceCleaner.class);

    private WorkspaceCleaner() {}

    public static void deleteRecursively(Path directory) {
        if (directory == null || !Files.exists(directory)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(directory)) {
            walk.sorted(Comparator.reverseOrder()).forEach(WorkspaceCleaner::deleteSinglePath);
        } catch (IOException ex) {
            LOG.warn("Failed to walk sandbox workspace {}: {}", directory, ex.getMessage());
        }
    }

    private static void deleteSinglePath(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ex) {
            LOG.debug("Could not delete sandbox path {}: {}", path, ex.getMessage());
        }
    }
}
