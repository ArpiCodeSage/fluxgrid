package com.fluxgrid.fluxgrid.failure;

import java.util.Objects;

public record Classification(
        FailureCategory category,
        double confidence,
        String rootCause,
        FailureAction recommendedAction,
        ClassificationSource source) {

    public Classification {
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(source, "source");
        if (Double.isNaN(confidence) || confidence < 0.0 || confidence > 1.0) {
            throw new IllegalArgumentException("confidence must be between 0 and 1");
        }
    }

    public Classification withSource(ClassificationSource newSource) {
        return new Classification(category, confidence, rootCause, recommendedAction, newSource);
    }
}
