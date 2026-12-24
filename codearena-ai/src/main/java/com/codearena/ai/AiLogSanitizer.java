package com.codearena.ai;

final class AiLogSanitizer {

    private static final int MAX_LEN = 300;

    private AiLogSanitizer() {}

    static String snippet(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String collapsed = raw.replaceAll("\\s+", " ").trim();
        if (collapsed.length() <= MAX_LEN) {
            return collapsed;
        }
        return collapsed.substring(0, MAX_LEN) + "...";
    }
}
