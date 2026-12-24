package com.codearena.execution.comparator;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public final class FloatToleranceOutputComparator implements OutputComparator {

    private static final double EPSILON = 1e-6;

    @Override
    public boolean matches(String expected, String actual) {
        List<String> expectedTokens = tokenize(expected);
        List<String> actualTokens = tokenize(actual);
        if (expectedTokens.size() != actualTokens.size()) {
            return false;
        }
        for (int i = 0; i < expectedTokens.size(); i++) {
            if (!tokensMatch(expectedTokens.get(i), actualTokens.get(i))) {
                return false;
            }
        }
        return true;
    }

    private List<String> tokenize(String text) {
        String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            return List.of();
        }
        return Arrays.asList(trimmed.split("\\s+"));
    }

    private boolean tokensMatch(String expectedToken, String actualToken) {
        Optional<Double> expectedNum = parseFinite(expectedToken);
        Optional<Double> actualNum = parseFinite(actualToken);
        if (expectedNum.isEmpty() && actualNum.isEmpty()) {
            return expectedToken.equals(actualToken);
        }
        if (expectedNum.isEmpty() || actualNum.isEmpty()) {
            return false;
        }
        return Math.abs(expectedNum.get() - actualNum.get()) <= EPSILON;
    }

    private Optional<Double> parseFinite(String token) {
        try {
            double value = Double.parseDouble(token);
            return Double.isFinite(value) ? Optional.of(value) : Optional.empty();
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }
    }
}
