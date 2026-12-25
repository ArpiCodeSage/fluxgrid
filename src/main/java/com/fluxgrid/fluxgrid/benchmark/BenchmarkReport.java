package com.fluxgrid.fluxgrid.benchmark;

import com.fluxgrid.fluxgrid.failure.ClassificationSource;
import com.fluxgrid.fluxgrid.failure.FailureAction;
import com.fluxgrid.fluxgrid.failure.FailureCategory;
import java.util.List;

public record BenchmarkReport(
        String model,
        String date,
        int caseCount,
        int maxRetries,
        long delayBetweenLlmCallsMs,
        long llmTimeoutMs,
        int blindWastedRetries,
        SystemReport rulesOnly,
        SystemReport triage) {

    public record SystemReport(
            String name,
            double accuracy,
            double accuracyOnAmbiguousCases,
            List<BenchmarkMetrics.CategoryScore> perCategory,
            int wastedRetries,
            int wronglyGivenUp,
            long p50LatencyMs,
            long p95LatencyMs,
            double fallbackRate,
            List<CaseResult> cases) {
    }

    public record CaseResult(
            String id,
            FailureCategory expected,
            FailureCategory predicted,
            ClassificationSource source,
            double confidence,
            FailureAction decision,
            long latencyMs,
            boolean correct,
            boolean ambiguous) {
    }
}