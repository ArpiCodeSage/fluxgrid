package com.fluxgrid.fluxgrid.benchmark;

import com.fluxgrid.fluxgrid.failure.FailureCategory;

public record BenchmarkCase(
        String id,
        String errorMessage,
        String stackTraceTail,
        FailureCategory expected, //correct failure category
        boolean ambiguous) //whether the failure is intentionally difficult to classify
        {

    // Would a retry have a chance to fix this failure? 
    public boolean retryHelps() {
        return expected == FailureCategory.TRANSIENT || expected == FailureCategory.DEPENDENCY;
    }
}