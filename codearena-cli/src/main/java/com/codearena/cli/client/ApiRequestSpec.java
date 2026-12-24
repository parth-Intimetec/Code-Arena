package com.codearena.cli.client;

import java.time.Duration;

public record ApiRequestSpec(
        String method, String path, String jsonBody, boolean authenticated, Duration timeout) {

    public static ApiRequestSpec get(String path, Duration timeout) {
        return new ApiRequestSpec("GET", path, "", true, timeout);
    }

    public static ApiRequestSpec post(String path, String jsonBody, Duration timeout) {
        return new ApiRequestSpec("POST", path, jsonBody, true, timeout);
    }

    public static ApiRequestSpec postPublic(String path, String jsonBody, Duration timeout) {
        return new ApiRequestSpec("POST", path, jsonBody, false, timeout);
    }

    public static ApiRequestSpec patch(String path, String jsonBody, Duration timeout) {
        return new ApiRequestSpec("PATCH", path, jsonBody, true, timeout);
    }
}
