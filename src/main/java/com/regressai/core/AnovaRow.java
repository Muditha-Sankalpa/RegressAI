package com.regressai.core;

/**
 * One row of an ANOVA table. {@code fStatistic}/{@code pValue} are only
 * populated on the Regression row; the Total row has no mean square.
 */
public record AnovaRow(String source, double sumOfSquares, int degreesOfFreedom,
                        Double meanSquare, Double fStatistic, Double pValue) {
}
