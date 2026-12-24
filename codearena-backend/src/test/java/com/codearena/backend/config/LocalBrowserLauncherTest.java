package com.codearena.backend.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class LocalBrowserLauncherTest {

    @Test
    void opensBoundLocalhostPortWhenEnabled() {
        List<URI> opened = new ArrayList<>();
        MockEnvironment env = new MockEnvironment().withProperty("local.server.port", "8091");
        LocalBrowserLauncher launcher =
                new LocalBrowserLauncher(new UiProperties(true), opened::add, env);

        launcher.openBrowserOnReady();

        assertThat(opened).containsExactly(URI.create("http://localhost:8091"));
    }

    @Test
    void skipsLaunchWhenAutoOpenIsDisabled() {
        List<URI> opened = new ArrayList<>();
        MockEnvironment env = new MockEnvironment().withProperty("local.server.port", "8091");
        LocalBrowserLauncher launcher =
                new LocalBrowserLauncher(new UiProperties(false), opened::add, env);

        launcher.openBrowserOnReady();

        assertThat(opened).isEmpty();
    }

    @Test
    void handlesLauncherFailureGracefullyWithoutPropagating() {
        BrowserLauncher failing =
                uri -> {
                    throw new IllegalStateException("Headless session");
                };
        MockEnvironment env = new MockEnvironment().withProperty("server.port", "8080");
        LocalBrowserLauncher launcher =
                new LocalBrowserLauncher(new UiProperties(true), failing, env);

        assertThatCode(launcher::openBrowserOnReady).doesNotThrowAnyException();
    }
}
