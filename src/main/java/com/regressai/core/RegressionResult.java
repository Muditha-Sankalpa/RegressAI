package com.regressai.core;

import java.util.List;

/**
 * Result of fitting Y = b0 + b1*X1 + ... + bk*Xk. coefficients[0] is the
 * intercept; coefficients[j] for j>=1 lines up with predictorNames.get(j-1).
 */
public record RegressionResult(
        int n,
        int p, // number of parameters, including the intercept (p = k + 1)
        List<String> predictorNames,
        double[] coefficients,
        double[] standardErrors,
        double[] tStats,
        double[] pValues,
        AnovaTable anova,
        double rSquared,
        double adjustedRSquared,
        double[] fitted,
        double[] residuals,
        List<ObservationDiagnostics> diagnostics
) {
    public double intercept() {
        return coefficients[0];
    }

    public double predict(double[] x) {
        double y = coefficients[0];
        for (int j = 0; j < x.length; j++) {
            y += coefficients[j + 1] * x[j];
        }
        return y;
    }
}
