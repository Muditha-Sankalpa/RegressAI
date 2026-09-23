package com.regressai.core;

/**
 * Everything you'd write on the board for a simple (one-predictor) linear
 * regression: the fitted line, its ANOVA table, and the pieces needed for
 * t-tests / confidence intervals on beta0 and beta1.
 */
public record SimpleRegressionResult(
        int n,
        double xBar, double yBar,
        double sxx, double sxy, double syy,
        double beta0, double beta1,
        double seBeta0, double seBeta1,
        double tBeta0, double tBeta1,
        double pBeta0, double pBeta1,
        AnovaTable anova,
        double rSquared,
        double[] fitted,
        double[] residuals
) {
    public double predict(double x0) {
        return beta0 + beta1 * x0;
    }
}
