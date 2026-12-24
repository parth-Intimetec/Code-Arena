package com.codearena.backend.config;

import java.net.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
@Profile("local")
public class LocalBrowserLauncher {

    private static final Logger LOG = LoggerFactory.getLogger(LocalBrowserLauncher.class);

    private final UiProperties uiProperties;
    private final BrowserLauncher browserLauncher;
    private final Environment environment;

    public LocalBrowserLauncher(
            UiProperties uiProperties, BrowserLauncher browserLauncher, Environment environment) {
        this.uiProperties = uiProperties;
        this.browserLauncher = browserLauncher;
        this.environment = environment;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void openBrowserOnReady() {
        if (!uiProperties.autoOpenBrowser()) {
            return;
        }
        String defaultPort = environment.getProperty("server.port", "8080");
        String port = environment.getProperty("local.server.port", defaultPort);
        URI uri = URI.create("http://localhost:" + port);
        openSafely(uri);
    }

    private void openSafely(URI uri) {
        try {
            browserLauncher.open(uri);
            LOG.info("Opened CodeArena Web UI in browser: {}", uri);
        } catch (RuntimeException ex) {
            LOG.warn("Could not auto-open browser at {}: {}", uri, ex.getMessage());
        }
    }
}
