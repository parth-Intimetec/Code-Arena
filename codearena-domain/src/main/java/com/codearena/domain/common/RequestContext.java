package com.codearena.domain.common;

public record RequestContext(String ipAddress) {

    public static final String UNKNOWN_IP = "unknown";

    public RequestContext {
        ipAddress = (ipAddress == null || ipAddress.isBlank()) ? UNKNOWN_IP : ipAddress.trim();
    }

    public static RequestContext unknown() {
        return new RequestContext(UNKNOWN_IP);
    }
}
