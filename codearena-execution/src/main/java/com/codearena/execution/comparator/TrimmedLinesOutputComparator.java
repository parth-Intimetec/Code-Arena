package com.codearena.execution.comparator;

import java.util.ArrayList;
import java.util.List;

public final class TrimmedLinesOutputComparator implements OutputComparator {

    @Override
    public boolean matches(String expected, String actual) {
        return normalizedLines(expected).equals(normalizedLines(actual));
    }

    private List<String> normalizedLines(String text) {
        String[] rawLines = text.split("\\R", -1);
        List<String> lines = new ArrayList<>(rawLines.length);
        for (String line : rawLines) {
            lines.add(line.stripTrailing());
        }
        while (!lines.isEmpty() && lines.getLast().isEmpty()) {
            lines.removeLast();
        }
        return lines;
    }
}
