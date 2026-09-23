package com.regressai.dataset;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns a raw CSV (header row + data rows) into a {@link ParsedCsv}. A
 * column is treated as numeric-and-regressable only if every one of its
 * values parses as a double <em>and</em> it isn't constant — anything else
 * (text categories, blanks, or a column like "EmployeeCount" that's the
 * same value on every row) is kept for preview but excluded from the set of
 * columns you can regress on. A constant column is perfectly collinear with
 * the intercept, which makes (X'X) singular the moment it's included in any
 * model, so it's excluded at the source rather than left to blow up later
 * in every endpoint that fits a model.
 */
public final class CsvParser {

    private static final char BOM = '﻿';

    private CsvParser() {
    }

    public static ParsedCsv parse(Reader reader) throws IOException {
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setTrim(true)
                .setIgnoreEmptyLines(true)
                .build();

        List<String> headers;
        List<List<String>> rawRows = new ArrayList<>();

        try (CSVParser csvParser = format.parse(reader)) {
            headers = new ArrayList<>(csvParser.getHeaderNames());
            if (!headers.isEmpty()) {
                headers.set(0, stripBom(headers.get(0)));
            }
            for (CSVRecord record : csvParser) {
                List<String> row = new ArrayList<>(headers.size());
                for (String h : csvParser.getHeaderNames()) {
                    row.add(record.isMapped(h) && record.isSet(h) ? record.get(h) : "");
                }
                rawRows.add(row);
            }
        }

        if (headers.isEmpty()) {
            throw new IllegalArgumentException("CSV has no header row");
        }

        int n = rawRows.size();
        List<String> numericHeaders = new ArrayList<>();
        Map<String, double[]> numericColumns = new LinkedHashMap<>();

        for (int c = 0; c < headers.size(); c++) {
            double[] values = new double[n];
            boolean numeric = n > 0;
            boolean constant = true;
            for (int r = 0; r < n; r++) {
                String raw = rawRows.get(r).get(c);
                try {
                    values[r] = Double.parseDouble(raw);
                } catch (NumberFormatException e) {
                    numeric = false;
                    break;
                }
                if (r > 0 && values[r] != values[0]) {
                    constant = false;
                }
            }
            if (numeric && !constant) {
                numericHeaders.add(headers.get(c));
                numericColumns.put(headers.get(c), values);
            }
        }

        return new ParsedCsv(headers, numericHeaders, numericColumns, rawRows);
    }

    private static String stripBom(String s) {
        return (!s.isEmpty() && s.charAt(0) == BOM) ? s.substring(1) : s;
    }
}
