package com.fluxgrid.fluxgrid.benchmark;

import com.fluxgrid.fluxgrid.failure.FailureCategory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class BenchmarkMetrics {

    private BenchmarkMetrics() { //Private constructor prevents other classes from creating objects of this class.
    }

    public record CategoryScore(FailureCategory category, int support,
                                double precision, double recall, double f1) {
    }

    public static double accuracy(List<FailureCategory> expected, List<FailureCategory> actual) {
        checkSameSize(expected, actual);
        if (expected.isEmpty()) {
            return 0.0;
        }
        int correct = 0;
        for (int i = 0; i < expected.size(); i++) {
            if (expected.get(i) == actual.get(i)) {
                correct++;
            }
        }
        return (double) correct / expected.size();
    }

    public static List<CategoryScore> perCategory(List<FailureCategory> expected,
                                                  List<FailureCategory> actual) { //calculates precision, recall and F1 score
        checkSameSize(expected, actual);
        List<CategoryScore> scores = new ArrayList<>();
        for (FailureCategory category : FailureCategory.values()) {
            int tp = 0;
            int fp = 0;
            int fn = 0;
            for (int i = 0; i < expected.size(); i++) {
                boolean isExpected = expected.get(i) == category;
                boolean isActual = actual.get(i) == category;
                if (isExpected && isActual) {
                    tp++;
                } else if (!isExpected && isActual) {
                    fp++;
                } else if (isExpected) {
                    fn++;
                }
            }
            double precision = tp + fp == 0 ? 0.0 : (double) tp / (tp + fp);
            double recall = tp + fn == 0 ? 0.0 : (double) tp / (tp + fn);
            double f1 = precision + recall == 0 ? 0.0 : 2 * precision * recall / (precision + recall);
            scores.add(new CategoryScore(category, tp + fn, precision, recall, f1));
        }
        return scores;
    }

    //latency means how long the classifier takes to process a failure.
    public static long percentile(List<Long> values, double percent) {
        if (values.isEmpty()) {
            return 0;
        }
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int rank = (int) Math.ceil(percent / 100.0 * sorted.size());
        int index = Math.min(Math.max(rank - 1, 0), sorted.size() - 1);
        return sorted.get(index);
    }

    private static void checkSameSize(List<?> a, List<?> b) {
        if (a.size() != b.size()) {
            throw new IllegalArgumentException("The two lists must have the same size");
        }
    }
}