package com.regressai.core;

import java.util.List;

/**
 * One row of a forward-selection / backward-elimination trace — mirrors the
 * step-by-step tables used to teach these procedures (variables in the
 * model, the ESS at this step, and the partial F-test that decided the
 * next move).
 */
public record SelectionStep(
        int stepNumber,
        List<String> variablesInModel,
        String action, // "ENTER", "REMOVE", or "STOP"
        String variableChanged,
        double ess,
        int residualDf,
        double partialF,
        double pValue
) {
}
