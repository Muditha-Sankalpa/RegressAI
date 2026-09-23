package com.regressai.agent;

import com.regressai.core.MultipleLinearRegression;
import com.regressai.core.RegressionResult;
import com.regressai.core.SelectionStep;
import com.regressai.core.VariableSelection;
import com.regressai.dataset.DatasetService;
import com.regressai.dataset.DatasetSummary;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * The agent's toolbox: everything a language model needs to actually run
 * regression analysis rather than hallucinate it.
 *
 * <p>Return types here must be concrete (not {@code Object}) — Spring AI's
 * tool scanner treats any method whose return type is assignable to
 * {@code Function}/{@code Supplier}/{@code Consumer} as a "functional-style"
 * tool definition and silently skips it, and {@code Object} matches that
 * check too. Exceptions are left to propagate: Spring AI catches them and
 * feeds the message back to the model as the tool result, so a bad column
 * name becomes something the model can read and recover from (e.g. by
 * calling {@link #getDatasetColumns} and retrying) instead of a failed
 * request.
 */
@Component
public class RegressionTools {

    private final DatasetService datasetService;

    public RegressionTools(DatasetService datasetService) {
        this.datasetService = datasetService;
    }

    @Tool(description = "List every dataset that has been uploaded, with its id, name, row count, and column names.")
    public List<DatasetSummary> listDatasets() {
        return datasetService.listAll();
    }

    @Tool(description = "Get the numeric columns available for regression in a dataset, plus a small preview of the raw rows. Call this before fitting a model if you're not sure of exact column names.")
    public DatasetSummary getDatasetColumns(@ToolParam(description = "The dataset id") Long datasetId) {
        return datasetService.summarize(datasetId);
    }

    @Tool(description = "Fit a linear regression model of a response column on one or more predictor columns (one predictor = simple regression, more = multiple regression). Returns the coefficients, standard errors, t-tests, the ANOVA table, R-squared, and per-observation diagnostics (leverage, studentized residuals, Cook's distance).")
    public RegressionResult fitRegressionModel(
            @ToolParam(description = "The dataset id") Long datasetId,
            @ToolParam(description = "Name of the numeric column to use as the response (Y)") String response,
            @ToolParam(description = "Names of the numeric columns to use as predictors (X)") List<String> predictors) {
        double[] y = datasetService.column(datasetId, response);
        double[][] x = datasetService.columns(datasetId, predictors);
        return MultipleLinearRegression.fit(x, y, predictors);
    }

    @Tool(description = "Run forward variable selection: starting from no predictors, repeatedly add the single most significant remaining candidate (by partial F-test) until none of the rest are significant at alphaToEnter. Returns the full step-by-step trace so you can explain how the final model was chosen.")
    public List<SelectionStep> runForwardSelection(
            @ToolParam(description = "The dataset id") Long datasetId,
            @ToolParam(description = "Name of the numeric response column (Y)") String response,
            @ToolParam(description = "Candidate predictor column names to consider adding") List<String> candidatePredictors,
            @ToolParam(description = "Significance level to enter a variable (defaults to 0.05 if omitted)", required = false) Double alphaToEnter) {
        double[] y = datasetService.column(datasetId, response);
        double[][] x = datasetService.columns(datasetId, candidatePredictors);
        String[] names = candidatePredictors.toArray(new String[0]);
        return VariableSelection.forwardSelection(x, names, y, alphaToEnter == null ? 0.05 : alphaToEnter);
    }

    @Tool(description = "Run backward variable elimination: starting from all candidates, repeatedly remove the single least significant predictor (by partial F-test) until every remaining one is significant at alphaToRemove. Returns the full step-by-step trace.")
    public List<SelectionStep> runBackwardElimination(
            @ToolParam(description = "The dataset id") Long datasetId,
            @ToolParam(description = "Name of the numeric response column (Y)") String response,
            @ToolParam(description = "Candidate predictor column names to consider, all included at the start") List<String> candidatePredictors,
            @ToolParam(description = "Significance level to keep a variable (defaults to 0.05 if omitted)", required = false) Double alphaToRemove) {
        double[] y = datasetService.column(datasetId, response);
        double[][] x = datasetService.columns(datasetId, candidatePredictors);
        String[] names = candidatePredictors.toArray(new String[0]);
        return VariableSelection.backwardElimination(x, names, y, alphaToRemove == null ? 0.05 : alphaToRemove);
    }
}
