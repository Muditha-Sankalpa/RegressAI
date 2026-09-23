package com.regressai.core;

import org.apache.commons.math3.linear.RealMatrix;
import org.apache.commons.math3.linear.RealVector;

import java.util.ArrayList;
import java.util.List;

/**
 * Leverage / discrepancy / influence diagnostics for a fitted linear model.
 *
 * <p>Leverage h_i comes straight from the hat matrix diagonal: h_i = x_i (X'X)^-1 x_i'.
 * The studentized residual is computed with the standard non-refit shortcut
 * (equivalent to actually deleting observation i and refitting) rather than
 * literally refitting the model n times.
 */
public final class Diagnostics {

    private Diagnostics() {
    }

    public static List<ObservationDiagnostics> compute(RealMatrix designMatrix, RealMatrix xtxInverse,
                                                         double[] residuals, double ems, int p) {
        int n = residuals.length;
        double s = Math.sqrt(ems);
        int dfResidual = n - p;
        double averageLeverage = (double) p / n;
        double leverageCutoff = (n < 30 ? 3.0 : 2.0) * averageLeverage;
        double cooksCutoff = 4.0 / dfResidual;

        List<ObservationDiagnostics> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            RealVector xi = designMatrix.getRowVector(i);
            double h = xi.dotProduct(xtxInverse.operate(xi));
            // guard against numerical noise pushing h to exactly 1 or above
            double oneMinusH = Math.max(1e-9, 1 - h);

            double e = residuals[i];
            double standardized = e / s;
            double internallyStudentized = e / (s * Math.sqrt(oneMinusH));

            // non-refit shortcut for the externally studentized (deleted) residual
            double denom = dfResidual - internallyStudentized * internallyStudentized;
            double studentized = denom > 0
                    ? internallyStudentized * Math.sqrt((dfResidual - 1.0) / denom)
                    : internallyStudentized;

            double cooksD = (h / oneMinusH) * (studentized * studentized / p);

            out.add(new ObservationDiagnostics(
                    i, h, standardized, studentized, cooksD,
                    h > leverageCutoff,
                    Math.abs(studentized) > 2.0,
                    cooksD > cooksCutoff
            ));
        }
        return out;
    }
}
