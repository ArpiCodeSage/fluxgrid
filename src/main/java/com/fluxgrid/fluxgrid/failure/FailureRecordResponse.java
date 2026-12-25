//RESPONSE DTO
package com.fluxgrid.fluxgrid.failure;

import java.time.Instant;
import java.util.UUID;

public record FailureRecordResponse(
        UUID id,
        UUID jobId,
        int attempt,
        String errorMessage,
        String stackTraceTail,
        FailureCategory category,
        double confidence,
        String rootCause,
        FailureAction recommendedAction,
        ClassificationSource source,
        FailureAction decidedAction,
        String decisionReason,
        Instant createdAt) {

    public static FailureRecordResponse from(FailureRecord r) {
        return new FailureRecordResponse(
                r.getId(),
                r.getJobId(),
                r.getAttempt(),
                r.getErrorMessage(),
                r.getStackTraceTail(),
                r.getCategory(),
                r.getConfidence(),
                r.getRootCause(),
                r.getRecommendedAction(),
                r.getSource(),
                r.getDecidedAction(),
                r.getDecisionReason(),
                r.getCreatedAt());
    }
}