package com.example.library.service;

import com.example.library.repo.CsvUtil;
import java.util.ArrayList;
import java.util.List;

public record Report(String title, List<String> headers, List<List<String>> rows) {
    //Converts the report into a single formatted string for printing to stdout
    public String render() {
        StringBuilder text = new StringBuilder();
        text.append(title).append('\n');
        text.append(String.join(" | ", headers)).append('\n');
        text.append("-".repeat(40)).append('\n');
        if (rows.isEmpty()) {
            text.append("(no rows)");
        } else {
            for (List<String> row : rows) {
                text.append(String.join(" | ", row)).append('\n');
            }
        }
        return text.toString().stripTrailing();
    }

    //Converts the same report into a List<String> ready to be written to a .csv file:
    public List<String> toCsvLines() {
        List<String> lines = new ArrayList<>();
        lines.add(CsvUtil.format(headers));
        for (List<String> row : rows) {
            lines.add(CsvUtil.format(row));
        }
        return lines;
    }
}
