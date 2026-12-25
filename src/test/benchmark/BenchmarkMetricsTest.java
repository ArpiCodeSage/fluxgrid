package com.fluxgrid.fluxgrid.benchmark;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fluxgrid.fluxgrid.failure.FailureCategory;
import java.util.List;
import org.junit.jupiter.api.Test;

class BenchmarkMetricsTest {

    private static final FailureCategory T = FailureCategory.TRANSIENT;
    private static final FailureCategory P = FailureCategory.PERMANENT;

    private BenchmarkMetrics.CategoryScore scoreOf(List<BenchmarkMetrics.CategoryScore> scores,
                                                   FailureCategory category) {
        return scores.stream().filter(s -> s.category() == category).findFirst().orElseThrow();
    }

    @Test
    void accuracyIsTheShareOfCorrectAnswers() {
        assertEquals(0.75, BenchmarkMetrics.accuracy(List.of(T, T, P, P), List.of(T, P, P, P)), 1e-9);
    }

    @Test
    void accuracyOfNothingIsZero() {
        assertEquals(0.0, BenchmarkMetrics.accuracy(List.of(), List.of()), 1e-9);
    }

    @Test
    void precisionRecallAndF1AreComputedPerCategory() {
        List<BenchmarkMetrics.CategoryScore> scores =
                BenchmarkMetrics.perCategory(List.of(T, T, P, P), List.of(T, P, P, P));

        BenchmarkMetrics.CategoryScore transientScore = scoreOf(scores, T);
        assertEquals(2, transientScore.support());
        assertEquals(1.0, transientScore.precision(), 1e-9);
        assertEquals(0.5, transientScore.recall(), 1e-9);
        assertEquals(2.0 / 3.0, transientScore.f1(), 1e-9);

        BenchmarkMetrics.CategoryScore permanentScore = scoreOf(scores, P);
        assertEquals(2.0 / 3.0, permanentScore.precision(), 1e-9);
        assertEquals(1.0, permanentScore.recall(), 1e-9);
        assertEquals(0.8, permanentScore.f1(), 1e-9);
    }

    @Test
    void aCategoryWithNoCasesScoresZeroInsteadOfCrashing() {
        List<BenchmarkMetrics.CategoryScore> scores =
                BenchmarkMetrics.perCategory(List.of(T, T), List.of(T, T));

        BenchmarkMetrics.CategoryScore resource = scoreOf(scores, FailureCategory.RESOURCE);
        assertEquals(0, resource.support());
        assertEquals(0.0, resource.f1(), 1e-9);
    }

    @Test
    void percentileUsesTheNearestRank() {
        List<Long> values = List.of(50L, 10L, 40L, 20L, 30L);
        assertEquals(30, BenchmarkMetrics.percentile(values, 50));
        assertEquals(50, BenchmarkMetrics.percentile(values, 95));
        assertEquals(0, BenchmarkMetrics.percentile(List.of(), 95));
    }
}