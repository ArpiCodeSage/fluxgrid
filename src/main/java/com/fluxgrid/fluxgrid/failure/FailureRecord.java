//JPA ENTITY

package com.fluxgrid.fluxgrid.failure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "failure_records",
        indexes = @Index(name = "idx_failure_records_job", columnList = "job_id"))
public class FailureRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "job_id", nullable = false)
    private UUID jobId;

    @Column(nullable = false)
    private int attempt;

    @Column(columnDefinition = "TEXT")
    private String errorMessage;

    @Column(columnDefinition = "TEXT")
    private String stackTraceTail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private FailureCategory category;

    @Column(nullable = false)
    private double confidence;

    @Column(columnDefinition = "TEXT")
    private String rootCause;

    @Enumerated(EnumType.STRING)
    private FailureAction recommendedAction;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ClassificationSource source;

    @Enumerated(EnumType.STRING)
    private FailureAction decidedAction;

    @Column(columnDefinition = "TEXT")
    private String decisionReason;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected FailureRecord() {
    }

    /** errorMessage and stackTraceTail must already be redacted by the caller. */
    public FailureRecord(UUID jobId, int attempt, String errorMessage,
                         String stackTraceTail, Classification classification) {
        this.jobId = jobId;
        this.attempt = attempt;
        this.errorMessage = errorMessage;
        this.stackTraceTail = stackTraceTail;
        this.category = classification.category();
        this.confidence = classification.confidence();
        this.rootCause = classification.rootCause();
        this.recommendedAction = classification.recommendedAction();
        this.source = classification.source();
    }

    @PrePersist
    public void onCreate() {
        createdAt = Instant.now();
    }

    public void recordDecision(FailureAction action, String reason) {
        this.decidedAction = action;
        this.decisionReason = reason;
    }

    public UUID getId() {
        return id;
    }

    public UUID getJobId() {
        return jobId;
    }

    public int getAttempt() {
        return attempt;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public String getStackTraceTail() {
        return stackTraceTail;
    }

    public FailureCategory getCategory() {
        return category;
    }

    public double getConfidence() {
        return confidence;
    }

    public String getRootCause() {
        return rootCause;
    }

    public FailureAction getRecommendedAction() {
        return recommendedAction;
    }

    public ClassificationSource getSource() {
        return source;
    }

    public FailureAction getDecidedAction() {
        return decidedAction;
    }

    public String getDecisionReason() {
        return decisionReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}