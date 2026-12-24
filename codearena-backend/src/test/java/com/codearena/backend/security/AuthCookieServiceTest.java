package com.codearena.backend.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.codearena.backend.config.JwtProperties;
import com.codearena.backend.config.SecurityProperties;
import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.identity.UserStatus;
import com.codearena.domain.identity.AuthSession;
import com.codearena.domain.identity.User;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class AuthCookieServiceTest {

    private final AuthCookieService cookieService =
            new AuthCookieService(
                    new SecurityProperties(true, 30, 20),
                    new JwtProperties("secret", "codearena", 15, 7));

    @Test
    void detectsCliClientHeaderCaseInsensitively() {
        MockHttpServletRequest cliReq = new MockHttpServletRequest();
        cliReq.addHeader(AuthCookieService.CLIENT_TYPE_HEADER, "CLI");
        MockHttpServletRequest browserReq = new MockHttpServletRequest();

        assertThat(cookieService.isCliClient(cliReq)).isTrue();
        assertThat(cookieService.isCliClient(browserReq)).isFalse();
    }

    @Test
    void attachesSecureHttpOnlySameSiteStrictCookies() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        cookieService.attachSessionCookies(response, sampleSession());
        List<String> headers = response.getHeaders(HttpHeaders.SET_COOKIE);

        assertThat(headers).hasSize(2);
        assertThat(headers.get(0))
                .startsWith("codearena_access=acc-1;")
                .contains("HttpOnly")
                .contains("Secure")
                .contains("SameSite=Strict")
                .contains("Path=/")
                .contains("Max-Age=900");
        assertThat(headers.get(1))
                .startsWith("codearena_refresh=ref-1;")
                .contains("HttpOnly")
                .contains("Secure")
                .contains("SameSite=Strict")
                .contains("Path=/")
                .contains("Max-Age=604800");
    }

    @Test
    void clearsCookiesAndAppliesNoStoreHeaders() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        cookieService.clearSessionCookies(response);
        cookieService.applyNoStoreHeaders(response);

        List<String> headers = response.getHeaders(HttpHeaders.SET_COOKIE);
        assertThat(headers)
                .hasSize(2)
                .allMatch(h -> h.contains("Max-Age=0") && h.contains("HttpOnly"));
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        assertThat(response.getHeader(HttpHeaders.PRAGMA)).isEqualTo("no-cache");
    }

    @Test
    void extractsNamedCookieSkippingBlanks() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(
                new Cookie("other", "x"), new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, "  "));

        assertThat(cookieService.extractCookie(request, AuthCookieService.ACCESS_COOKIE_NAME))
                .isEmpty();
        assertThat(cookieService.extractCookie(request, "other")).contains("x");
        assertThat(cookieService.extractCookie(new MockHttpServletRequest(), "other")).isEmpty();
    }

    private AuthSession sampleSession() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        User user =
                new User(
                        1L,
                        "alice",
                        "alice@example.com",
                        "hash",
                        UserRole.LEARNER,
                        UserStatus.ACTIVE,
                        1200,
                        now,
                        now);
        return new AuthSession("acc-1", "ref-1", 900L, user);
    }
}
