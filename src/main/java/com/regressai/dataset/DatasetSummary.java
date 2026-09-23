package com.regressai.dataset;

import java.time.Instant;
import java.util.List;

public record DatasetSummary(
        Long id,
        String name,
        Instant uploadedAt,
        int rowCount,
        List<String> columnNames,
        List<String> numericColumnNames,
        List<String> previewHeaders,
        List<List<String>> previewRows
) {
}
