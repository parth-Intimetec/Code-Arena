package com.codearena.cli.format;

import java.util.ArrayList;
import java.util.List;

public final class AsciiTable {

    private static final int MAX_CELL_WIDTH = 56;

    private final List<String> headers;
    private final List<List<String>> rows = new ArrayList<>();

    private AsciiTable(List<String> headers) {
        this.headers = headers;
    }

    public static AsciiTable of(String... headers) {
        return new AsciiTable(List.of(headers));
    }

    public AsciiTable addRow(Object... values) {
        List<String> cells = new ArrayList<>(headers.size());
        for (int i = 0; i < headers.size(); i++) {
            String raw = i < values.length && values[i] != null ? values[i].toString() : "";
            cells.add(normalizeCell(raw));
        }
        rows.add(cells);
        return this;
    }

    public String render() {
        int[] widths = computeWidths();
        String separator = buildSeparator(widths);
        StringBuilder out = new StringBuilder();
        out.append(separator).append('\n');
        out.append(formatRow(headers, widths)).append('\n');
        out.append(separator).append('\n');
        for (List<String> row : rows) {
            out.append(formatRow(row, widths)).append('\n');
        }
        out.append(separator);
        return out.toString();
    }

    private int[] computeWidths() {
        int[] widths = new int[headers.size()];
        for (int i = 0; i < headers.size(); i++) {
            widths[i] = headers.get(i).length();
        }
        for (List<String> row : rows) {
            expandWidths(widths, row);
        }
        return widths;
    }

    private void expandWidths(int[] widths, List<String> row) {
        for (int i = 0; i < widths.length; i++) {
            widths[i] = Math.max(widths[i], row.get(i).length());
        }
    }

    private String buildSeparator(int[] widths) {
        StringBuilder sb = new StringBuilder("+");
        for (int width : widths) {
            sb.append("-".repeat(width + 2)).append('+');
        }
        return sb.toString();
    }

    private String formatRow(List<String> cells, int[] widths) {
        StringBuilder sb = new StringBuilder("|");
        for (int i = 0; i < widths.length; i++) {
            String value = cells.get(i);
            sb.append(' ')
                    .append(value)
                    .append(" ".repeat(widths[i] - value.length()))
                    .append(" |");
        }
        return sb.toString();
    }

    private String normalizeCell(String raw) {
        String singleLine = raw.replaceAll("[\\r\\n\\t]+", " ").trim();
        if (singleLine.length() <= MAX_CELL_WIDTH) {
            return singleLine;
        }
        return singleLine.substring(0, MAX_CELL_WIDTH - 3) + "...";
    }
}
