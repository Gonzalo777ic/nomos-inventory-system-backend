package com.valeerp.catalog.csv;

import com.valeerp.kernel.DomainException;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Lectura y escritura de CSV (RFC 4180), con protección frente a fórmulas de hoja de cálculo. */
final class CsvCodec {

    private static final char COMMA = ',';
    private static final char SEMICOLON = ';';
    private static final char QUOTE = '"';
    private static final char BOM = '\uFEFF';
    private static final char GUARD = '\'';
    private static final String FORMULA_STARTS = "=+-@\t\r";

    record Record(int line, List<String> cells) {
    }

    private CsvCodec() {
    }

    static List<Record> parse(String input) {
        String text = !input.isEmpty() && input.charAt(0) == BOM ? input.substring(1) : input;
        char delimiter = detectDelimiter(text);
        List<Record> records = new ArrayList<>();
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        int line = 1;
        int start = 1;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == QUOTE) {
                    if (i + 1 < text.length() && text.charAt(i + 1) == QUOTE) {
                        cell.append(QUOTE);
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    if (c == '\n') {
                        line++;
                    }
                    cell.append(c);
                }
            } else if (c == QUOTE && cell.length() == 0) {
                quoted = true;
            } else if (c == delimiter) {
                cells.add(clean(cell));
                cell.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                cells.add(clean(cell));
                cell.setLength(0);
                addIfPresent(records, start, cells);
                cells = new ArrayList<>();
                line++;
                start = line;
            } else {
                cell.append(c);
            }
        }
        if (quoted) {
            throw new DomainException("Hay comillas sin cerrar en la línea " + start);
        }
        cells.add(clean(cell));
        addIfPresent(records, start, cells);
        return records;
    }

    static String write(List<List<String>> rows) {
        StringBuilder out = new StringBuilder().append(BOM);
        for (List<String> row : rows) {
            out.append(row.stream().map(CsvCodec::escape).collect(Collectors.joining(String.valueOf(COMMA))));
            out.append("\r\n");
        }
        return out.toString();
    }

    private static void addIfPresent(List<Record> records, int line, List<String> cells) {
        if (cells.stream().anyMatch(value -> !value.isEmpty())) {
            records.add(new Record(line, cells));
        }
    }

    private static char detectDelimiter(String text) {
        int end = text.indexOf('\n');
        String header = end < 0 ? text : text.substring(0, end);
        long commas = header.chars().filter(c -> c == COMMA).count();
        long semicolons = header.chars().filter(c -> c == SEMICOLON).count();
        return semicolons > commas ? SEMICOLON : COMMA;
    }

    private static String clean(StringBuilder cell) {
        String value = cell.toString().trim();
        if (value.length() > 1 && value.charAt(0) == GUARD && FORMULA_STARTS.indexOf(value.charAt(1)) >= 0) {
            return value.substring(1);
        }
        return value;
    }

    private static String escape(String raw) {
        String value = raw == null ? "" : raw;
        if (!value.isEmpty() && FORMULA_STARTS.indexOf(value.charAt(0)) >= 0) {
            value = GUARD + value;
        }
        if (value.indexOf(COMMA) >= 0 || value.indexOf(SEMICOLON) >= 0 || value.indexOf(QUOTE) >= 0
                || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            return QUOTE + value.replace("\"", "\"\"") + QUOTE;
        }
        return value;
    }
}
