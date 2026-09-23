package com.regressai.core;

import org.apache.commons.math3.distribution.FDistribution;
import org.apache.commons.math3.distribution.TDistribution;

/**
 * Ordinary least squares for a single predictor, worked directly from the
 * textbook normal equations (Sxx, Sxy, Syy) rather than matrix algebra, so
 * the arithmetic can be checked by hand against a worked example.
 *
 * <p>See {@link MultipleLinearRegression} for the general k-predictor case.
 */
public final class SimpleLinearRegression {

    private SimpleLinearRegression() {
    }

    public static SimpleRegressionResult fit(double[] x, double[] y) {
        if (x.length != y.length) {
            throw new IllegalArgumentException("x and y must be the same length");
        }
        int n = x.length;
        if (n < 3) {
            throw new IllegalArgumentException("need at least 3 observations to fit and test a simple regression");
        }

        double xBar = mean(x);
        double yBar = mean(y);

        double sxx = 0, sxy = 0, syy = 0;
        for (int i = 0; i < n; i++) {
            double dx = x[i] - xBar;
            double dy = y[i] - yBar;
            sxx += dx * dx;
            sxy += dx * dy;
            syy += dy * dy;
        }
        if (sxx == 0) {
            throw new IllegalArgumentException("all x values are identical; slope is undefined");
        }

        double beta1 = sxy / sxx;
        double beta0 = yBar - beta1 * xBar;

        double[] fitted = new double[n];
        double[] residuals = new double[n];
        for (int i = 0; i < n; i++) {
            fitted[i] = beta0 + beta1 * x[i];
            residuals[i] = y[i] - fitted[i];
        }

        double rss = beta1 * beta1 * sxx;
        double ess = Math.max(syy - rss, 0); // guard against float noise
        int dfRegression = 1;
        int dfResidual = n - 2;
        double ems = ess / dfResidual;

        double fStat = (rss / dfRegression) / ems;
        double fP = 1 - new FDistribution(dfRegression, dfResidual).cumulativeProbability(fStat);
        AnovaTable anova = AnovaTable.build(rss, ess, dfRegression, dfResidual, fStat, fP);

        double seBeta1 = Math.sqrt(ems / sxx);
        double seBeta0 = Math.sqrt(ems * (1.0 / n + (xBar * xBar) / sxx));

        double tBeta1 = beta1 / seBeta1;
        double tBeta0 = beta0 / seBeta0;

        TDistribution tDist = new TDistribution(dfResidual);
        double pBeta1 = 2 * (1 - tDist.cumulativeProbability(Math.abs(tBeta1)));
        double pBeta0 = 2 * (1 - tDist.cumulativeProbability(Math.abs(tBeta0)));

        return new SimpleRegressionResult(n, xBar, yBar, sxx, sxy, syy, beta0, beta1,
                seBeta0, seBeta1, tBeta0, tBeta1, pBeta0, pBeta1, anova, anova.rSquared(), fitted, residuals);
    }

    /** 100(1-alpha)% CI for the slope beta1. */
    public static double[] confidenceIntervalForSlope(SimpleRegressionResult r, double alpha) {
        double crit = tCritical(r.anova().residual().degreesOfFreedom(), alpha);
        double margin = crit * r.seBeta1();
        return new double[]{r.beta1() - margin, r.beta1() + margin};
    }

    /** 100(1-alpha)% CI for the mean response E(Y) at X = x0. */
    public static double[] confidenceIntervalForMeanResponse(SimpleRegressionResult r, double x0, double alpha) {
        int dfRes = r.anova().residual().degreesOfFreedom();
        double ems = r.anova().errorMeanSquare();
        double crit = tCritical(dfRes, alpha);
        double se = Math.sqrt(ems * (1.0 / r.n() + Math.pow(x0 - r.xBar(), 2) / r.sxx()));
        double point = r.predict(x0);
        double margin = crit * se;
        return new double[]{point - margin, point + margin};
    }

    /** 100(1-alpha)% prediction interval for one new individual observation at X = x0. */
    public static double[] predictionIntervalForIndividual(SimpleRegressionResult r, double x0, double alpha) {
        int dfRes = r.anova().residual().degreesOfFreedom();
        double ems = r.anova().errorMeanSquare();
        double crit = tCritical(dfRes, alpha);
        double se = Math.sqrt(ems * (1 + 1.0 / r.n() + Math.pow(x0 - r.xBar(), 2) / r.sxx()));
        double point = r.predict(x0);
        double margin = crit * se;
        return new double[]{point - margin, point + margin};
    }

    private static double tCritical(int df, double alpha) {
        return new TDistribution(df).inverseCumulativeProbability(1 - alpha / 2);
    }

    private static double mean(double[] a) {
        double s = 0;
        for (double v : a) s += v;
        return s / a.length;
    }
}
