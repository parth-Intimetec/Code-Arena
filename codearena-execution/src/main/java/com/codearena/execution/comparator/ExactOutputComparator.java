package com.codearena.execution.comparator;

public final class ExactOutputComparator implements OutputComparator {

    @Override
    public boolean matches(String expected, String actual) {
        return normalizeLineEndings(expected).equals(normalizeLineEndings(actual));
    }

    private String normalizeLineEndings(String text) {
        return text.replace("\r\n", "\n").replace('\r', '\n');
    }
}
