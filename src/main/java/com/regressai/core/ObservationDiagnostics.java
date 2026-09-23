package com.regressai.core;

/**
 * Per-observation regression diagnostics: how far its X is from the rest
 * (leverage), how far its Y is from what the model predicts (discrepancy,
 * via the studentized residual), and how much it actually swings the fitted
 * line if removed (Cook's distance).
 */
public record ObservationDiagnostics(
        int index,
        double leverage,
        double standardizedResidual,
        double studentizedResidual,
        double cooksDistance,
        boolean highLeverage,
        boolean outlier,
        boolean influential
) {
}
