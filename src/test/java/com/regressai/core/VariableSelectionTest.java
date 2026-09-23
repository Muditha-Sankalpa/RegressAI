package com.regressai.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class VariableSelectionTest {

    // x1 is strongly, linearly related to y. x2 is an irrelevant predictor
    // (its values don't track y at all). Deterministic, no randomness, so
    // the test is fully reproducible.
    private static final String[] NAMES = {"x1", "x2"};
    private static final double[][] X = {
            {1, 5}, {2, 1}, {3, 4}, {4, 2}, {5, 5}, {6, 1},
            {7, 4}, {8, 2}, {9, 5}, {10, 1}, {11, 4}, {12, 2}
    };
    private static final double[] NOISE = {
            0.2, -0.3, 0.1, -0.1, 0.3, -0.2, 0.05, -0.05, 0.15, -0.15, 0.25, -0.25
    };
    private static final double[] Y = buildY();

    private static double[] buildY() {
        double[] y = new double[X.length];
        for (int i = 0; i < X.length; i++) {
            y[i] = 5 + 3 * X[i][0] + NOISE[i]; // y depends only on x1
        }
        return y;
    }

    @Test
    void forwardSelectionEntersTheRelevantVariableFirst() {
        List<SelectionStep> steps = VariableSelection.forwardSelection(X, NAMES, Y, 0.05);

        assertThat(steps).isNotEmpty();
        assertThat(steps.get(0).action()).isEqualTo("ENTER");
        assertThat(steps.get(0).variableChanged()).isEqualTo("x1");
    }

    @Test
    void backwardEliminationKeepsTheRelevantVariable() {
        List<SelectionStep> steps = VariableSelection.backwardElimination(X, NAMES, Y, 0.05);

        assertThat(steps).isNotEmpty();
        SelectionStep last = steps.get(steps.size() - 1);
        assertThat(last.variablesInModel()).contains("x1");
    }
}
