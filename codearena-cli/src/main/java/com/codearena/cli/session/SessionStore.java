package com.codearena.cli.session;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.UserPrincipal;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import tools.jackson.databind.json.JsonMapper;

public class SessionStore {

    private static final String ENV_HOME = "CODEARENA_HOME";
    private static final Set<PosixFilePermission> OWNER_ONLY_POSIX =
            EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);

    private final Path configDir;
    private final JsonMapper jsonMapper;

    public SessionStore() {
        this(defaultConfigDir());
    }

    public SessionStore(Path configDir) {
        this.configDir = configDir;
        this.jsonMapper = JsonMapper.builder().build();
    }

    public Path sessionFile() {
        return configDir.resolve("session.json");
    }

    public Path historyFile() {
        return configDir.resolve("history");
    }

    public CliSession load() {
        Path file = sessionFile();
        if (!Files.isRegularFile(file)) {
            return CliSession.empty();
        }
        try {
            String json = Files.readString(file, StandardCharsets.UTF_8);
            CliSession parsed = jsonMapper.readValue(json, CliSession.class);
            return parsed == null ? CliSession.empty() : parsed;
        } catch (IOException | RuntimeException ignored) {
            return CliSession.empty();
        }
    }

    public void save(CliSession session) {
        try {
            Files.createDirectories(configDir);
            Path file = sessionFile();
            String json = jsonMapper.writerWithDefaultPrettyPrinter().writeValueAsString(session);
            Files.writeString(file, json, StandardCharsets.UTF_8);
            restrictOwnerOnly(file);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to persist CLI session file", ex);
        }
    }

    public void clearTokens() {
        save(load().withoutTokens());
    }

    public void updateBaseUrl(String baseUrl) {
        if (baseUrl == null
                || (!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://"))) {
            throw new IllegalArgumentException("Base URL must start with http:// or https://");
        }
        save(load().withBaseUrl(baseUrl));
    }

    private void restrictOwnerOnly(Path file) {
        if (trySetPosixPermissions(file)) {
            return;
        }
        trySetWindowsAcl(file);
    }

    private boolean trySetPosixPermissions(Path file) {
        PosixFileAttributeView view =
                Files.getFileAttributeView(file, PosixFileAttributeView.class);
        if (view == null) {
            return false;
        }
        try {
            view.setPermissions(OWNER_ONLY_POSIX);
            return true;
        } catch (IOException | UnsupportedOperationException ignored) {
            return false;
        }
    }

    private void trySetWindowsAcl(Path file) {
        AclFileAttributeView view = Files.getFileAttributeView(file, AclFileAttributeView.class);
        if (view == null) {
            return;
        }
        try {
            UserPrincipal owner = view.getOwner();
            AclEntry entry =
                    AclEntry.newBuilder()
                            .setType(AclEntryType.ALLOW)
                            .setPrincipal(owner)
                            .setPermissions(EnumSet.allOf(AclEntryPermission.class))
                            .build();
            view.setAcl(List.of(entry));
        } catch (IOException | UnsupportedOperationException ignored) {
            // Best-effort ACL tightening on supported filesystems.
        }
    }

    private static Path defaultConfigDir() {
        String override = System.getenv(ENV_HOME);
        if (override != null && !override.isBlank()) {
            return Path.of(override.trim());
        }
        return Path.of(System.getProperty("user.home"), ".codearena");
    }
}
