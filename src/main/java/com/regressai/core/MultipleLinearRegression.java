package com.regressai.core;

import org.apache.commons.math3.distribution.FDistribution;
import org.apache.commons.math3.distribution.TDistribution;
import org.apache.commons.math3.linear.Array2DRowRealMatrix;
import org.apache.commons.math3.linear.MatrixUtils;
import org.apache.commons.math3.linear.RealMatrix;

import java.util.ArrayList;
import java.util.List;

/**
 * OLS via the normal equations in matrix form: beta = (X'X)^-1 X'Y.
 * This is the general k-predictor case; {@link SimpleLinearRegression} is
 * kept separate because it's solved directly from Sxx/Sxy (no matrix
 * algebra needed with a single predictor), which is easier to hand-check.
 */
public final class MultipleLinearRegression {

    private MultipleLinearRegression() {
    }

    public static RegressionResult fit(double[][] x, double[] y, List<String> predictorNames) {
        int n = y.length;
        if (x.length != n) {
            throw new IllegalArgumentException("x and y must have the same number of rows");
        }
        int k = predictorNames.size();
        if (k == 0) {
            throw new IllegalArgumentException("need at least one predictor; use the intercept-only ESS/TSS directly for the null model");
        }
        int p = k + 1;
        if (n <= p) {
            throw new IllegalArgumentException("need more observations (n=" + n + ") than parameters (p=" + p + ") to fit this model");
        }

        RealMatrix design = buildDesignMatrix(x, n, k);
        RealMatrix xt = design.transpose();
        RealMatrix xtx = xt.multiply(design);
        RealMatrix xtxInverse = MatrixUtils.inverse(xtx);

        double[] yColumn = y.clone();
        RealMatrix xty = xt.multiply(new Array2DRowRealMatrix(yColumn));
        RealMatrix betaMatrix = xtxInverse.multiply(xty);
        double[] coefficients = betaMatrix.getColumn(0);

        double[] fitted = design.operate(coefficients);
        double[] residuals = new double[n];
        double ess = 0;
        double yBar = mean(y);
        double tss = 0;
        for (int i = 0; i < n; i++) {
            residuals[i] = y[i] - fitted[i];
            ess += residuals[i] * residuals[i];
            tss += (y[i] - yBar) * (y[i] - yBar);
        }
        double rss = Math.max(tss - ess, 0);

        int dfRegression = k;
        int dfResidual = n - p;
        double rms = rss / dfRegression;
        double ems = ess / dfResidual;
        double fStat = rms / ems;
        double fP = 1 - new FDistribution(dfRegression, dfResidual).cumulativeProbability(fStat);
        AnovaTable anova = AnovaTable.build(rss, ess, dfRegression, dfResidual, fStat, fP);

        RealMatrix varCovar = xtxInverse.scalarMultiply(ems);
        double[] se = new double[p];
        double[] tStats = new double[p];
        double[] pValues = new double[p];
        TDistribution tDist = new TDistribution(dfResidual);
        for (int j = 0; j < p; j++) {
            se[j] = Math.sqrt(varCovar.getEntry(j, j));
            tStats[j] = coefficients[j] / se[j];
            pValues[j] = 2 * (1 - tDist.cumulativeProbability(Math.abs(tStats[j])));
        }

        double rSquared = rss / tss;
        double adjustedRSquared = 1 - (1 - rSquared) * (n - 1.0) / dfResidual;

        List<ObservationDiagnostics> diagnostics = Diagnostics.compute(design, xtxInverse, residuals, ems, p);

        return new RegressionResult(n, p, predictorNames, coefficients, se, tStats, pValues,
                anova, rSquared, adjustedRSquared, fitted, residuals, diagnostics);
    }

    /** Fits only a subset of columns of a larger predictor matrix, by index. */
    public static RegressionResult fitSubset(double[][] fullX, String[] allNames, int[] columnIndices, double[] y) {
        int n = fullX.length;
        double[][] subX = new double[n][columnIndices.length];
        List<String> names = new ArrayList<>();
        for (int c = 0; c < columnIndices.length; c++) {
            int col = columnIndices[c];
            names.add(allNames[col]);
            for (int i = 0; i < n; i++) {
                subX[i][c] = fullX[i][col];
            }
        }
        return fit(subX, y, names);
    }

    /** ESS/df for the intercept-only ("null") model — every prediction is just ybar. */
    public static double interceptOnlyEss(double[] y) {
        double yBar = mean(y);
        double ess = 0;
        for (double v : y) {
            ess += (v - yBar) * (v - yBar);
        }
        return ess;
    }

    private static RealMatrix buildDesignMatrix(double[][] x, int n, int k) {
        double[][] data = new double[n][k + 1];
        for (int i = 0; i < n; i++) {
            data[i][0] = 1.0;
            System.arraycopy(x[i], 0, data[i], 1, k);
        }
        return new Array2DRowRealMatrix(data, false);
    }

    private static double mean(double[] a) {
        double s = 0;
        for (double v : a) s += v;
        return s / a.length;
    }
}
