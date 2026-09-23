package com.regressai.core;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Golden-value test: plastic hardness vs. hours-since-molding, from the
 * ST3006 lecture notes (Lesson 3, Table 01). Verified by hand:
 * beta1 = 2.034375, beta0 = 168.6, R^2 = 0.973, F* = 506.6.
 */
class SimpleLinearRegressionTest {

    private static final double[] HOURS = {
            16, 16, 16, 16, 24, 24, 24, 24, 32, 32, 32, 32, 40, 40, 40, 40
    };
    private static final double[] HARDNESS = {
            199, 205, 196, 200, 218, 220, 215, 223, 237, 234, 235, 230, 250, 248, 253, 246
    };

    @Test
    void fitsTheHandVerifiedCoefficients() {
        SimpleRegressionResult r = SimpleLinearRegression.fit(HOURS, HARDNESS);

        assertThat(r.beta1()).isCloseTo(2.034375, within(1e-3));
        assertThat(r.beta0()).isCloseTo(168.6, within(1e-2));
        assertThat(r.xBar()).isCloseTo(28.0, within(1e-9));
        assertThat(r.sxx()).isCloseTo(1280.0, within(1e-6));
        assertThat(r.sxy()).isCloseTo(2604.0, within(1e-6));
    }

    @Test
    void reproducesTheAnovaTableAndRSquared() {
        SimpleRegressionResult r = SimpleLinearRegression.fit(HOURS, HARDNESS);

        assertThat(r.rSquared()).isCloseTo(0.973, within(1e-3));
        assertThat(r.anova().regression().degreesOfFreedom()).isEqualTo(1);
        assertThat(r.anova().residual().degreesOfFreedom()).isEqualTo(14);
        assertThat(r.anova().regression().fStatistic()).isCloseTo(506.6, within(1.0));
        // strongly significant relationship
        assertThat(r.anova().regression().pValue()).isLessThan(1e-10);
    }

    @Test
    void slopeTTestMatchesHandCalculation() {
        SimpleRegressionResult r = SimpleLinearRegression.fit(HOURS, HARDNESS);

        assertThat(r.tBeta1()).isCloseTo(22.5, within(0.1));
        // F* for a simple regression must equal t^2 for the slope
        assertThat(r.anova().regression().fStatistic()).isCloseTo(r.tBeta1() * r.tBeta1(), within(0.5));
    }

    @Test
    void confidenceAndPredictionIntervalsBehaveAsExpected() {
        SimpleRegressionResult r = SimpleLinearRegression.fit(HOURS, HARDNESS);

        double[] betaCi = SimpleLinearRegression.confidenceIntervalForSlope(r, 0.05);
        assertThat(betaCi[0]).isCloseTo(1.84, within(0.01));
        assertThat(betaCi[1]).isCloseTo(2.23, within(0.01));

        double[] meanCi = SimpleLinearRegression.confidenceIntervalForMeanResponse(r, 30, 0.05);
        double[] predPi = SimpleLinearRegression.predictionIntervalForIndividual(r, 30, 0.05);

        // point estimate must match beta0 + beta1 * x0
        assertThat(r.predict(30)).isCloseTo(229.63, within(0.01));

        // prediction interval for one new point must always be wider than
        // the confidence interval for the mean at the same x0
        double meanWidth = meanCi[1] - meanCi[0];
        double predWidth = predPi[1] - predPi[0];
        assertThat(predWidth).isGreaterThan(meanWidth);
    }
}
