package com.regressai.core;

import org.apache.commons.math3.distribution.FDistribution;

import java.util.ArrayList;
import java.util.List;

/**
 * Forward selection and backward elimination, driven by the same partial-F
 * comparison used in {@code MultipleLinearRegression}'s full-vs-reduced-model
 * test — one variable enters or leaves at a time.
 */
public final class VariableSelection {

    private VariableSelection() {
    }

    /** Adds the single most significant variable at each step while p &lt; alphaToEnter. */
    public static List<SelectionStep> forwardSelection(double[][] allX, String[] names, double[] y, double alphaToEnter) {
        int n = y.length;
        List<Integer> included = new ArrayList<>();
        List<Integer> remaining = new ArrayList<>();
        for (int i = 0; i < names.length; i++) remaining.add(i);

        List<SelectionStep> steps = new ArrayList<>();
        double currentEss = MultipleLinearRegression.interceptOnlyEss(y);
        int stepNumber = 0;

        while (!remaining.isEmpty()) {
            int bestIdx = -1;
            double bestF = Double.NEGATIVE_INFINITY;
            double bestP = Double.POSITIVE_INFINITY;
            double bestEss = 0;
            int bestDf = 0;

            for (int candidate : remaining) {
                int[] cols = withExtra(included, candidate);
                RegressionResult larger = MultipleLinearRegression.fitSubset(allX, names, cols, y);
                double essLarger = larger.anova().residual().sumOfSquares();
                int dfLarger = larger.anova().residual().degreesOfFreedom();

                double f = (currentEss - essLarger) / (essLarger / dfLarger);
                double p = 1 - new FDistribution(1, dfLarger).cumulativeProbability(Math.max(f, 0));

                if (f > bestF) {
                    bestF = f;
                    bestP = p;
                    bestIdx = candidate;
                    bestEss = essLarger;
                    bestDf = dfLarger;
                }
            }

            stepNumber++;
            if (bestP < alphaToEnter) {
                included.add(bestIdx);
                remaining.remove(Integer.valueOf(bestIdx));
                steps.add(new SelectionStep(stepNumber, namesOf(included, names), "ENTER",
                        names[bestIdx], bestEss, bestDf, bestF, bestP));
                currentEss = bestEss;
            } else {
                steps.add(new SelectionStep(stepNumber, namesOf(included, names), "STOP",
                        names[bestIdx], bestEss, bestDf, bestF, bestP));
                break;
            }
        }
        return steps;
    }

    /** Removes the single least significant variable at each step while p &gt; alphaToRemove. */
    public static List<SelectionStep> backwardElimination(double[][] allX, String[] names, double[] y, double alphaToRemove) {
        int n = y.length;
        List<Integer> included = new ArrayList<>();
        for (int i = 0; i < names.length; i++) included.add(i);

        List<SelectionStep> steps = new ArrayList<>();
        int stepNumber = 0;

        double[] currentEssHolder = {essFor(allX, names, included, y)};
        int[] currentDfHolder = {dfFor(n, included.size())};

        while (!included.isEmpty()) {
            int worstIdx = -1;
            double worstF = Double.POSITIVE_INFINITY;
            double worstP = Double.NEGATIVE_INFINITY;

            for (int candidate : included) {
                List<Integer> reduced = new ArrayList<>(included);
                reduced.remove(Integer.valueOf(candidate));
                double reducedEss = essFor(allX, names, reduced, y);

                double f = (reducedEss - currentEssHolder[0]) / (currentEssHolder[0] / currentDfHolder[0]);
                double p = 1 - new FDistribution(1, currentDfHolder[0]).cumulativeProbability(Math.max(f, 0));

                if (f < worstF) {
                    worstF = f;
                    worstP = p;
                    worstIdx = candidate;
                }
            }

            stepNumber++;
            if (worstP > alphaToRemove) {
                included.remove(Integer.valueOf(worstIdx));
                steps.add(new SelectionStep(stepNumber, namesOf(included, names), "REMOVE",
                        names[worstIdx], currentEssHolder[0], currentDfHolder[0], worstF, worstP));
                currentEssHolder[0] = essFor(allX, names, included, y);
                currentDfHolder[0] = dfFor(n, included.size());
            } else {
                steps.add(new SelectionStep(stepNumber, namesOf(included, names), "STOP",
                        names[worstIdx], currentEssHolder[0], currentDfHolder[0], worstF, worstP));
                break;
            }
        }
        return steps;
    }

    /** Mallows' Cp: subsets with Cp close to p (the parameter count) show little bias. */
    public static double cp(double essSubset, double sigmaHatSquared, int p, int n) {
        return essSubset / sigmaHatSquared + (2.0 * p - n);
    }

    private static double essFor(double[][] allX, String[] names, List<Integer> cols, double[] y) {
        if (cols.isEmpty()) {
            return MultipleLinearRegression.interceptOnlyEss(y);
        }
        RegressionResult fit = MultipleLinearRegression.fitSubset(allX, names, toArray(cols), y);
        return fit.anova().residual().sumOfSquares();
    }

    private static int dfFor(int n, int numPredictors) {
        return numPredictors == 0 ? n - 1 : n - numPredictors - 1;
    }

    private static int[] toArray(List<Integer> list) {
        return list.stream().mapToInt(Integer::intValue).toArray();
    }

    private static int[] withExtra(List<Integer> list, int extra) {
        int[] out = new int[list.size() + 1];
        for (int i = 0; i < list.size(); i++) out[i] = list.get(i);
        out[list.size()] = extra;
        return out;
    }

    private static List<String> namesOf(List<Integer> indices, String[] names) {
        List<String> out = new ArrayList<>();
        for (int i : indices) out.add(names[i]);
        return out;
    }
}
