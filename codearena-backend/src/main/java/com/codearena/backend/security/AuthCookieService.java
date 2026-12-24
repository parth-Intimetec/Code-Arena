package com.codearena.backend.security;

import com.codearena.backend.config.JwtProperties;
import com.codearena.backend.config.SecurityProperties;
import com.codearena.domain.identity.AuthSession;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class AuthCookieService {

    public static final String ACCESS_COOKIE_NAME = "codearena_access";
    public static final String REFRESH_COOKIE_NAME = "codearena_refresh";
    public static final String CLIENT_TYPE_HEADER = "X-Client-Type";
    public static final String CLI_CLIENT_TYPE = "cli";

    private static final String SAME_SITE_STRICT = "Strict";
    private static final String COOKIE_PATH = "/";

    private final SecurityProperties securityProperties;
    private final JwtProperties jwtProperties;

    public AuthCookieService(SecurityProperties securityProperties, JwtProperties jwtProperties) {
        this.securityProperties = securityProperties;
        this.jwtProperties = jwtProperties;
    }

    public boolean isCliClient(HttpServletRequest request) {
        String clientType = request.getHeader(CLIENT_TYPE_HEADER);
        return clientType != null && CLI_CLIENT_TYPE.equalsIgnoreCase(clientType.trim());
    }

    public void attachSessionCookies(HttpServletResponse response, AuthSession session) {
        Duration accessTtl = Duration.ofSeconds(session.accessTokenExpiresInSeconds());
        Duration refreshTtl = Duration.ofDays(jwtProperties.refreshTokenTtlDays());
        addCookie(response, ACCESS_COOKIE_NAME, session.accessToken(), accessTtl);
        addCookie(response, REFRESH_COOKIE_NAME, session.refreshToken(), refreshTtl);
    }

    public void clearSessionCookies(HttpServletResponse response) {
        addCookie(response, ACCESS_COOKIE_NAME, "", Duration.ZERO);
        addCookie(response, REFRESH_COOKIE_NAME, "", Duration.ZERO);
    }

    public void applyNoStoreHeaders(HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader(HttpHeaders.PRAGMA, "no-cache");
    }

    public Optional<String> extractCookie(HttpServletRequest request, String cookieName) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        for (Cookie cookie : cookies) {
            if (cookieName.equals(cookie.getName())) {
                return nonBlankValue(cookie.getValue());
            }
        }
        return Optional.empty();
    }

    private void addCookie(
            HttpServletResponse response, String name, String value, Duration maxAge) {
        ResponseCookie cookie =
                ResponseCookie.from(name, value)
                        .httpOnly(true)
                        .secure(securityProperties.cookieSecure())
                        .sameSite(SAME_SITE_STRICT)
                        .path(COOKIE_PATH)
                        .maxAge(maxAge)
                        .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private Optional<String> nonBlankValue(String rawValue) {
        if (rawValue == null) {
            return Optional.empty();
        }
        String trimmed = rawValue.trim();
        return trimmed.isEmpty() ? Optional.empty() : Optional.of(trimmed);
    }
}
