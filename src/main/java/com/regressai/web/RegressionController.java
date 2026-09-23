package com.regressai.web;

import com.regressai.core.MultipleLinearRegression;
import com.regressai.core.RegressionResult;
import com.regressai.core.SelectionStep;
import com.regressai.core.VariableSelection;
import com.regressai.dataset.DatasetService;
import com.regressai.web.dto.FitModelRequest;
import com.regressai.web.dto.SelectionRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Fits models directly against a stored dataset by column name. A single
 * predictor is just the k=1 case of {@link MultipleLinearRegression} (see
 * the cross-check test against {@code SimpleLinearRegression}), so there's
 * no separate "simple regression" endpoint.
 */
@RestController
@RequestMapping("/api/datasets/{datasetId}/models")
public class RegressionController {

    private final DatasetService datasetService;

    public RegressionController(DatasetService datasetService) {
        this.datasetService = datasetService;
    }

    @PostMapping
    public RegressionResult fit(@PathVariable Long datasetId, @Valid @RequestBody FitModelRequest request) {
        double[] y = datasetService.column(datasetId, request.response());
        double[][] x = datasetService.columns(datasetId, request.predictors());
        return MultipleLinearRegression.fit(x, y, request.predictors());
    }

    @PostMapping("/forward-selection")
    public List<SelectionStep> forwardSelection(@PathVariable Long datasetId, @Valid @RequestBody SelectionRequest request) {
        double[] y = datasetService.column(datasetId, request.response());
        double[][] x = datasetService.columns(datasetId, request.candidates());
        String[] names = request.candidates().toArray(new String[0]);
        return VariableSelection.forwardSelection(x, names, y, request.alphaOrDefault());
    }

    @PostMapping("/backward-elimination")
    public List<SelectionStep> backwardElimination(@PathVariable Long datasetId, @Valid @RequestBody SelectionRequest request) {
        double[] y = datasetService.column(datasetId, request.response());
        double[][] x = datasetService.columns(datasetId, request.candidates());
        String[] names = request.candidates().toArray(new String[0]);
        return VariableSelection.backwardElimination(x, names, y, request.alphaOrDefault());
    }
}
