package com.regressai.dataset;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class DatasetService {

    private static final int PREVIEW_ROWS = 8;

    private final DatasetRepository repository;

    public DatasetService(DatasetRepository repository) {
        this.repository = repository;
    }

    public DatasetSummary upload(String name, MultipartFile file) {
        String rawCsv;
        try {
            rawCsv = new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalArgumentException("Could not read the uploaded file", e);
        }

        ParsedCsv parsed = parseOrThrow(rawCsv);
        if (parsed.numericHeaders().isEmpty()) {
            throw new IllegalArgumentException("No numeric columns were found in this CSV — regression needs at least one.");
        }
        if (parsed.rowCount() < 3) {
            throw new IllegalArgumentException("Need at least 3 data rows to fit a model (found " + parsed.rowCount() + ").");
        }

        Dataset dataset = new Dataset();
        dataset.setName((name == null || name.isBlank()) ? file.getOriginalFilename() : name);
        dataset.setUploadedAt(Instant.now());
        dataset.setRowCount(parsed.rowCount());
        dataset.setRawCsv(rawCsv);

        Dataset saved = repository.save(dataset);
        return toSummary(saved, parsed);
    }

    public List<DatasetSummary> listAll() {
        return repository.findAll().stream()
                .map(d -> toSummary(d, parseOrThrow(d.getRawCsv())))
                .toList();
    }

    public DatasetSummary summarize(Long datasetId) {
        Dataset dataset = getOrThrow(datasetId);
        return toSummary(dataset, parseOrThrow(dataset.getRawCsv()));
    }

    public Dataset getOrThrow(Long datasetId) {
        return repository.findById(datasetId)
                .orElseThrow(() -> new NoSuchElementException("No dataset with id " + datasetId));
    }

    public ParsedCsv parse(Long datasetId) {
        return parseOrThrow(getOrThrow(datasetId).getRawCsv());
    }

    public double[] column(Long datasetId, String columnName) {
        return column(parse(datasetId), columnName);
    }

    public double[] column(ParsedCsv parsed, String columnName) {
        double[] values = parsed.numericColumns().get(columnName);
        if (values == null) {
            throw new IllegalArgumentException("'" + columnName + "' is not a numeric column. Numeric columns are: "
                    + parsed.numericHeaders());
        }
        return values;
    }

    public double[][] columns(Long datasetId, List<String> columnNames) {
        ParsedCsv parsed = parse(datasetId);
        int n = parsed.rowCount();
        double[][] out = new double[n][columnNames.size()];
        for (int c = 0; c < columnNames.size(); c++) {
            double[] col = column(parsed, columnNames.get(c));
            for (int r = 0; r < n; r++) {
                out[r][c] = col[r];
            }
        }
        return out;
    }

    private ParsedCsv parseOrThrow(String rawCsv) {
        try {
            return CsvParser.parse(new StringReader(rawCsv));
        } catch (IOException e) {
            throw new IllegalStateException("Failed to parse CSV content", e);
        }
    }

    private DatasetSummary toSummary(Dataset dataset, ParsedCsv parsed) {
        int previewCount = Math.min(PREVIEW_ROWS, parsed.rawRows().size());
        return new DatasetSummary(
                dataset.getId(),
                dataset.getName(),
                dataset.getUploadedAt(),
                dataset.getRowCount(),
                parsed.allHeaders(),
                parsed.numericHeaders(),
                parsed.allHeaders(),
                parsed.rawRows().subList(0, previewCount)
        );
    }
}
