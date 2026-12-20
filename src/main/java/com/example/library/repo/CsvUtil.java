package com.example.library.repo;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Formats and parses CSV lines. Fields with commas or quotes are wrapped in quotes. */
public final class CsvUtil {
    private CsvUtil() { }

    /** Joins fields into one CSV line. */
    public static String format(List<String> fields) {
        return fields.stream()
                .map(CsvUtil::escape)
                .collect(Collectors.joining(","));
    }

    private static String escape(String field) {
        // a line break would split one record into two lines, so turn it into a space
        String clean = field.replace("\r", " ").replace("\n", " ");
        if (clean.contains(",") || clean.contains("\"")) {
            return "\"" + clean.replace("\"", "\"\"") + "\"";
        }
        return clean;
    }

    /** Splits one CSV line into fields. Throws IllegalArgumentException for a malformed line. */
    public static List<String> parse(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (inQuotes) {
            throw new IllegalArgumentException("unclosed quote");
        }
        fields.add(current.toString());
        return fields;
    }
}