package com.regressai.dataset;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * A stored CSV upload. We keep only the raw text and re-parse on demand
 * (see {@code DatasetService#parse}) rather than also persisting derived
 * metadata like column names — a snapshot taken at upload time would go
 * stale the moment the parsing logic changes (which is exactly what
 * happened during development: a CsvParser fix to exclude constant columns
 * and strip a UTF-8 BOM had no effect on already-uploaded datasets, because
 * their column-name lists had been frozen into the database at upload
 * time). Re-parsing the raw text is cheap at the sizes this tool targets,
 * and it means there's exactly one source of truth.
 */
@Entity
@Table(name = "datasets")
@Getter
@Setter
@NoArgsConstructor
public class Dataset {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private Instant uploadedAt;

    @Column(nullable = false)
    private Integer rowCount;

    @Lob
    @Column(nullable = false)
    private String rawCsv;
}
