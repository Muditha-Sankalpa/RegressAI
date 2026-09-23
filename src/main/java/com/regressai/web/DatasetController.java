package com.regressai.web;

import com.regressai.dataset.DatasetService;
import com.regressai.dataset.DatasetSummary;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/datasets")
public class DatasetController {

    private final DatasetService datasetService;

    public DatasetController(DatasetService datasetService) {
        this.datasetService = datasetService;
    }

    @PostMapping(consumes = "multipart/form-data")
    public ResponseEntity<DatasetSummary> upload(@RequestParam("file") MultipartFile file,
                                                  @RequestParam(value = "name", required = false) String name) {
        DatasetSummary summary = datasetService.upload(name, file);
        return ResponseEntity.status(HttpStatus.CREATED).body(summary);
    }

    @GetMapping
    public List<DatasetSummary> list() {
        return datasetService.listAll();
    }

    @GetMapping("/{id}")
    public DatasetSummary get(@PathVariable Long id) {
        return datasetService.summarize(id);
    }
}
