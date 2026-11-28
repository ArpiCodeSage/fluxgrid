package com.fluxgrid.fluxgrid.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "job_dependencies",
        uniqueConstraints = @UniqueConstraint(columnNames = {"parent_id", "child_id"}),
        indexes = @Index(name = "idx_job_dependencies_child", columnList = "child_id"))
public class JobDependency {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "parent_id", nullable = false)
    private UUID parentId;

    @Column(name = "child_id", nullable = false)
    private UUID childId;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected JobDependency() {
    }

    public JobDependency(UUID parentId, UUID childId) {
        this.parentId = parentId;
        this.childId = childId;
    }

    @PrePersist
    public void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getParentId() {
        return parentId;
    }

    public UUID getChildId() {
        return childId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}