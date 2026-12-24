package com.codearena.backend.config;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class ChromeSystemBrowserLauncher implements BrowserLauncher {

    @Override
    public void open(URI uri) {
        if (isWindows() && tryLaunchChromeWindows(uri)) {
            return;
        }
        if (tryDesktopBrowse(uri)) {
            return;
        }
        if (isWindows()) {
            launchWindowsDefault(uri);
            return;
        }
        throw new IllegalStateException("No supported browser launcher available for " + uri);
    }

    private boolean isWindows() {
        String os = System.getProperty("os.name", "");
        return os.toLowerCase(Locale.ROOT).contains("win");
    }

    private boolean tryLaunchChromeWindows(URI uri) {
        Optional<Path> chrome = findChromeExecutable();
        if (chrome.isEmpty()) {
            return false;
        }
        startCommand(List.of(chrome.get().toString(), uri.toString()));
        return true;
    }

    private Optional<Path> findChromeExecutable() {
        for (String envVar : List.of("ProgramFiles", "ProgramFiles(x86)", "LOCALAPPDATA")) {
            String base = System.getenv(envVar);
            if (base == null || base.isBlank()) {
                continue;
            }
            Path candidate = Path.of(base, "Google", "Chrome", "Application", "chrome.exe");
            if (Files.isRegularFile(candidate)) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    private boolean tryDesktopBrowse(URI uri) {
        if (!Desktop.isDesktopSupported()) {
            return false;
        }
        Desktop desktop = Desktop.getDesktop();
        if (!desktop.isSupported(Desktop.Action.BROWSE)) {
            return false;
        }
        try {
            desktop.browse(uri);
            return true;
        } catch (IOException ex) {
            throw new IllegalStateException("Desktop browse failed for " + uri, ex);
        }
    }

    private void launchWindowsDefault(URI uri) {
        startCommand(List.of("cmd", "/c", "start", "", uri.toString()));
    }

    private void startCommand(List<String> command) {
        try {
            new ProcessBuilder(command).start();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to start browser command", ex);
        }
    }
}
