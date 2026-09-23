package com.regressai.core;

/**
 * TSS = RSS + ESS, split into the three familiar rows: Regression, Residual, Total.
 */
public record AnovaTable(AnovaRow regression, AnovaRow residual, AnovaRow total) {

    public static AnovaTable build(double rss, double ess, int dfRegression, int dfResidual,
                                    double fStatistic, double fPValue) {
        double rms = rss / dfRegression;
        double ems = ess / dfResidual;
        double tss = rss + ess;
        int dfTotal = dfRegression + dfResidual;

        AnovaRow regressionRow = new AnovaRow("Regression", rss, dfRegression, rms, fStatistic, fPValue);
        AnovaRow residualRow = new AnovaRow("Residual", ess, dfResidual, ems, null, null);
        AnovaRow totalRow = new AnovaRow("Total", tss, dfTotal, null, null, null);
        return new AnovaTable(regressionRow, residualRow, totalRow);
    }

    public double rSquared() {
        return regression.sumOfSquares() / total.sumOfSquares();
    }

    public double errorMeanSquare() {
        return residual.meanSquare();
    }
}
