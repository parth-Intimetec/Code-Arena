package com.codearena.cli.session;

public record CliSession(
        String baseUrl, String accessToken, String refreshToken, String username, String role) {

    public static final String DEFAULT_BASE_URL = "http://localhost:8080";

    public CliSession {
        baseUrl = (baseUrl == null || baseUrl.isBlank()) ? DEFAULT_BASE_URL : stripSlash(baseUrl);
        accessToken = safeString(accessToken);
        refreshToken = safeString(refreshToken);
        username = safeString(username);
        role = safeString(role);
    }

    public static CliSession empty() {
        return new CliSession(DEFAULT_BASE_URL, "", "", "", "");
    }

    public boolean isAuthenticated() {
        return !accessToken.isBlank();
    }

    public boolean hasRefreshToken() {
        return !refreshToken.isBlank();
    }

    public CliSession withBaseUrl(String newBaseUrl) {
        return new CliSession(newBaseUrl, accessToken, refreshToken, username, role);
    }

    public CliSession withTokens(
            String newAccess, String newRefresh, String newUsername, String newRole) {
        return new CliSession(baseUrl, newAccess, newRefresh, newUsername, newRole);
    }

    public CliSession withoutTokens() {
        return new CliSession(baseUrl, "", "", "", "");
    }

    private static String stripSlash(String url) {
        String trimmed = url.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    private static String safeString(String value) {
        return value == null ? "" : value;
    }
}
