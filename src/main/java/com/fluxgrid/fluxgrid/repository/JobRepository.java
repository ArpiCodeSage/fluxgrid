package com.fluxgrid.fluxgrid.repository;

import com.fluxgrid.fluxgrid.entity.Job;
import com.fluxgrid.fluxgrid.entity.JobStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobRepository extends JpaRepository<Job, UUID> {

    Page<Job> findByStatus(JobStatus status, Pageable pageable);

    long countByStatus(JobStatus status);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Job j SET j.status = :cancelled, j.updatedAt = :now "
            + "WHERE j.id = :id AND j.status = :pending")
    int cancelIfPending(@Param("id") UUID id,
            @Param("pending") JobStatus pending,
            @Param("cancelled") JobStatus cancelled,
            @Param("now") Instant now);

    @Query(value = """
            SELECT j.* FROM jobs j
            WHERE j.status = 'PENDING'
              AND (j.next_run_at IS NULL OR j.next_run_at <= now())
              AND NOT EXISTS (
                    SELECT 1 FROM job_dependencies d
                    JOIN jobs p ON p.id = d.parent_id /*this gives us access to the status of the parent jobs stored in jobs j*/
                    WHERE d.child_id = j.id AND p.status <> 'COMPLETED')
            ORDER BY j.priority DESC, j.created_at ASC
            LIMIT 1
            FOR UPDATE OF j SKIP LOCKED
            """, nativeQuery = true)
    Optional<Job> findNextPendingForClaim();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Job j SET j.leaseExpiresAt = :leaseUntil, j.updatedAt = :now "
            + "WHERE j.id = :id AND j.workerId = :workerId AND j.status = :running")
    int extendLease(@Param("id") UUID id,
            @Param("workerId") String workerId,
            @Param("running") JobStatus running,
            @Param("leaseUntil") Instant leaseUntil,
            @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Job j SET j.status = :held, j.workerId = null, j.claimedAt = null, "
            + "j.leaseExpiresAt = null, j.lastError = :error, j.updatedAt = :now "
            + "WHERE j.id = :id AND j.workerId = :workerId AND j.status = :running")
    int markHeld(@Param("id") UUID id,
            @Param("workerId") String workerId,
            @Param("running") JobStatus running,
            @Param("held") JobStatus held,
            @Param("error") String error,
            @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Job j SET j.status = :completed, j.completedAt = :now, "
            + "j.updatedAt = :now, j.leaseExpiresAt = null "
            + "WHERE j.id = :id AND j.workerId = :workerId AND j.status = :running")
    int markCompleted(@Param("id") UUID id,
            @Param("workerId") String workerId,
            @Param("running") JobStatus running,
            @Param("completed") JobStatus completed,
            @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Job j SET j.status = :pending, j.attempts = 0, j.nextRunAt = :now, "
            + "j.workerId = null, j.claimedAt = null, j.leaseExpiresAt = null, "
            + "j.completedAt = null, j.updatedAt = :now "
            + "WHERE j.id = :id AND j.status IN (:paused, :escalated)")
    int resumeIfHeld(@Param("id") UUID id,
            @Param("paused") JobStatus paused,
            @Param("escalated") JobStatus escalated,
            @Param("pending") JobStatus pending,
            @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE jobs j
            SET status = 'CANCELLED',
                last_error = 'Cancelled: a job it depends on failed or was cancelled',
                updated_at = now()
            WHERE j.status = 'PENDING'
              AND EXISTS (
                    SELECT 1 FROM job_dependencies d
                    JOIN jobs p ON p.id = d.parent_id
                    WHERE d.child_id = j.id AND p.status IN ('DEAD_LETTER', 'CANCELLED')) 
            """, nativeQuery = true)
    int cancelBlockedChildren();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Job j SET j.status = :pending, j.workerId = null, j.claimedAt = null, "
            + "j.leaseExpiresAt = null, j.nextRunAt = :nextRunAt, j.lastError = :error, "
            + "j.updatedAt = :now "
            + "WHERE j.id = :id AND j.workerId = :workerId AND j.status = :running")//when a job fails, it's status remains running
    int markForRetry(@Param("id") UUID id,
            @Param("workerId") String workerId,
            @Param("running") JobStatus running,
            @Param("pending") JobStatus pending,
            @Param("error") String error,
            @Param("nextRunAt") Instant nextRunAt,
            @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true) //move a job into DLQ
    @Query("UPDATE Job j SET j.status = :deadLetter, j.completedAt = :now, "
            + "j.updatedAt = :now, j.leaseExpiresAt = null, j.lastError = :error "
            + "WHERE j.id = :id AND j.workerId = :workerId AND j.status = :running")
    int markDeadLetter(@Param("id") UUID id,
            @Param("workerId") String workerId,
            @Param("running") JobStatus running,
            @Param("deadLetter") JobStatus deadLetter,
            @Param("error") String error,
            @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Job j SET j.status = :pending, j.workerId = null, j.claimedAt = null, "
            + "j.leaseExpiresAt = null, j.updatedAt = :now, j.lastError = :error "
            + "WHERE j.status = :running AND j.leaseExpiresAt < :now")
    int reapExpired(@Param("pending") JobStatus pending,
            @Param("running") JobStatus running,
            @Param("error") String error,
            @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Job j SET j.status = :deadLetter, j.workerId = null, j.claimedAt = null, "
            + "j.leaseExpiresAt = null, j.completedAt = :now, j.updatedAt = :now, "
            + "j.lastError = :error "
            + "WHERE j.status = :running AND j.leaseExpiresAt < :now "
            + "AND j.attempts > j.maxRetries")
    int deadLetterExhaustedExpired(@Param("deadLetter") JobStatus deadLetter,
            @Param("running") JobStatus running,
            @Param("error") String error,
            @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Job j SET j.status = :pending, j.attempts = 0, j.nextRunAt = :now, "
            + "j.workerId = null, j.claimedAt = null, j.leaseExpiresAt = null, "
            + "j.completedAt = null, j.updatedAt = :now "
            + "WHERE j.id = :id AND j.status = :deadLetter")
    int replayIfDeadLetter(@Param("id") UUID id,
            @Param("deadLetter") JobStatus deadLetter,
            @Param("pending") JobStatus pending,
            @Param("now") Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT j FROM Job j WHERE j.id = :id")
    Optional<Job> findByIdForUpdate(@Param("id") UUID id);
}//Spring Data JPA will implement these automatically.it will create an implementation of the interface at runtime.
