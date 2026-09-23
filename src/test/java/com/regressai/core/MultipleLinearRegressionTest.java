package com.regressai.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class MultipleLinearRegressionTest {

    private static final double[] HOURS = {
            16, 16, 16, 16, 24, 24, 24, 24, 32, 32, 32, 32, 40, 40, 40, 40
    };
    private static final double[] HARDNESS = {
            199, 205, 196, 200, 218, 220, 215, 223, 237, 234, 235, 230, 250, 248, 253, 246
    };

    @Test
    void withOnePredictorItAgreesExactlyWithSimpleLinearRegression() {
        SimpleRegressionResult simple = SimpleLinearRegression.fit(HOURS, HARDNESS);

        double[][] x = new double[HOURS.length][1];
        for (int i = 0; i < HOURS.length; i++) x[i][0] = HOURS[i];
        RegressionResult multiple = MultipleLinearRegression.fit(x, HARDNESS, List.of("hours"));

        assertThat(multiple.intercept()).isCloseTo(simple.beta0(), within(1e-6));
        assertThat(multiple.coefficients()[1]).isCloseTo(simple.beta1(), within(1e-6));
        assertThat(multiple.rSquared()).isCloseTo(simple.rSquared(), within(1e-9));
        assertThat(multiple.anova().regression().fStatistic())
                .isCloseTo(simple.anova().regression().fStatistic(), within(1e-6));
        assertThat(multiple.tStats()[1]).isCloseTo(simple.tBeta1(), within(1e-6));
    }

    @Test
    void recoversKnownCoefficientsFromASyntheticTwoPredictorModel() {
        // y = 5 + 3*x1 - 2*x2 exactly (no noise) -> OLS must recover this exactly
        double[][] x = {
                {1, 2}, {2, 1}, {3, 4}, {4, 3}, {5, 6}, {6, 5},
                {7, 8}, {8, 7}, {9, 10}, {10, 9}, {11, 12}, {12, 11}
        };
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            y[i] = 5 + 3 * x[i][0] - 2 * x[i][1];
        }

        RegressionResult r = MultipleLinearRegression.fit(x, y, List.of("x1", "x2"));

        assertThat(r.intercept()).isCloseTo(5.0, within(1e-6));
        assertThat(r.coefficients()[1]).isCloseTo(3.0, within(1e-6));
        assertThat(r.coefficients()[2]).isCloseTo(-2.0, within(1e-6));
        assertThat(r.rSquared()).isCloseTo(1.0, within(1e-9));
    }

    @Test
    void diagnosticsFlagAClearOutlier() {
        double[][] x = new double[HOURS.length][1];
        double[] y = HARDNESS.clone();
        for (int i = 0; i < HOURS.length; i++) x[i][0] = HOURS[i];
        y[0] = y[0] + 200; // inject a gross outlier

        RegressionResult r = MultipleLinearRegression.fit(x, y, List.of("hours"));

        assertThat(r.diagnostics().get(0).outlier()).isTrue();
        assertThat(Math.abs(r.diagnostics().get(0).studentizedResidual())).isGreaterThan(2.0);
    }
}
