package com.codearena.cli.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SessionStoreTest {

    @TempDir Path tempDir;

    @Test
    void returnsEmptyDefaultSessionWhenFileDoesNotExist() {
        SessionStore store = new SessionStore(tempDir);

        CliSession loaded = store.load();

        assertThat(loaded.baseUrl()).isEqualTo(CliSession.DEFAULT_BASE_URL);
        assertThat(loaded.isAuthenticated()).isFalse();
        assertThat(loaded.hasRefreshToken()).isFalse();
    }

    @Test
    void persistsRoundTripsAndClearsTokensWhileKeepingBaseUrl() {
        SessionStore store = new SessionStore(tempDir);
        store.updateBaseUrl("http://localhost:8081/");
        CliSession withTokens = store.load().withTokens("acc-123", "ref-456", "alice", "LEARNER");

        store.save(withTokens);
        CliSession reloaded = store.load();

        assertThat(reloaded.baseUrl()).isEqualTo("http://localhost:8081");
        assertThat(reloaded.accessToken()).isEqualTo("acc-123");
        assertThat(reloaded.refreshToken()).isEqualTo("ref-456");
        assertThat(reloaded.username()).isEqualTo("alice");
        assertThat(reloaded.role()).isEqualTo("LEARNER");

        store.clearTokens();
        CliSession cleared = store.load();

        assertThat(cleared.baseUrl()).isEqualTo("http://localhost:8081");
        assertThat(cleared.isAuthenticated()).isFalse();
        assertThat(cleared.hasRefreshToken()).isFalse();
    }

    @Test
    void rejectsBaseUrlWithoutHttpScheme() {
        SessionStore store = new SessionStore(tempDir);

        assertThatThrownBy(() -> store.updateBaseUrl("ftp://example.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("http://");
    }
}
