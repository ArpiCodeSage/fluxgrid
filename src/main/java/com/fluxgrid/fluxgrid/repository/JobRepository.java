package com.fluxgrid.fluxgrid.repository;

import com.fluxgrid.fluxgrid.entity.Job;
import com.fluxgrid.fluxgrid.entity.JobStatus;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface JobRepository extends JpaRepository<Job, UUID> {

    Page<Job> findByStatus(JobStatus status, Pageable pageable);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Job j SET j.status = :cancelled, j.updatedAt = :now "
            + "WHERE j.id = :id AND j.status = :pending") //Java Persistence Query Language(JPQL)
    int cancelIfPending(@Param("id") UUID id,
                        @Param("pending") JobStatus pending,
                        @Param("cancelled") JobStatus cancelled,
                        @Param("now") Instant now);


    @Query(value = """
            SELECT * FROM jobs
            WHERE status = 'PENDING'
            ORDER BY priority DESC, created_at ASC
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<Job> findNextPendingForClaim();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Job j SET j.leaseExpiresAt = :leaseUntil, j.updatedAt = :now "
            + "WHERE j.workerId = :workerId AND j.status = :running")
    int extendLeases(@Param("workerId") String workerId,
                     @Param("running") JobStatus running,
                     @Param("leaseUntil") Instant leaseUntil,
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
    @Query("UPDATE Job j SET j.status = :failed, j.completedAt = :now, "
            + "j.updatedAt = :now, j.leaseExpiresAt = null, j.lastError = :error "
            + "WHERE j.id = :id AND j.workerId = :workerId AND j.status = :running")
    int markFailed(@Param("id") UUID id,
                   @Param("workerId") String workerId,
                   @Param("running") JobStatus running,
                   @Param("failed") JobStatus failed,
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

}//Spring Data JPA will implement these automatically.it will create an implementation of the interface at runtime.
