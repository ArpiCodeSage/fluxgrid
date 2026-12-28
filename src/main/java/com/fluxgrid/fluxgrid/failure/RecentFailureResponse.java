package com.fluxgrid.fluxgrid.failure;

import java.time.Instant;
import java.util.UUID;

/** One row of the "recent triage decisions" list. The long texts are left out on purpose. */
public record RecentFailureResponse(
        UUID jobId,
        String jobName,
        int attempt,
        FailureCategory category,
        double confidence,
        ClassificationSource source,
        FailureAction decidedAction,
        String decisionReason,
        Instant createdAt) {
//r is an existing failure record and jobName is the associated job name.
    public static RecentFailureResponse from(FailureRecord r, String jobName) {
        return new RecentFailureResponse(
                r.getJobId(),
                jobName,
                r.getAttempt(),
                r.getCategory(),
                r.getConfidence(),
                r.getSource(),
                r.getDecidedAction(),
                r.getDecisionReason(),
                r.getCreatedAt());
    }
}