package com.regressai.dataset;

import java.util.List;
import java.util.Map;

/**
 * A parsed CSV: every column as raw strings (for preview) plus whichever
 * columns parsed cleanly as numbers (usable as regression variables).
 */
public record ParsedCsv(
        List<String> allHeaders,
        List<String> numericHeaders,
        Map<String, double[]> numericColumns,
        List<List<String>> rawRows
) {
    public int rowCount() {
        return rawRows.size();
    }
}
