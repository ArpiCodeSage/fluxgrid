//worker-related job lifecycle. handles operations associated with workers claiming and executing jobs.
package com.fluxgrid.fluxgrid.service;

import com.fluxgrid.fluxgrid.entity.Job;
import com.fluxgrid.fluxgrid.entity.JobStatus;
import com.fluxgrid.fluxgrid.repository.JobRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobExecutionService {

    private final JobRepository jobRepository;
    private final long leaseSeconds;

    public JobExecutionService(JobRepository jobRepository,
                               @Value("${fluxgrid.worker.lease-seconds:30}") long leaseSeconds) {
        this.jobRepository = jobRepository;
        this.leaseSeconds = leaseSeconds;
    }

    @Transactional
    public Optional<Job> claimNext(String workerId) {
        Optional<Job> next = jobRepository.findNextPendingForClaim();
        next.ifPresent(job -> {
            Instant now = Instant.now();
            job.claim(workerId, now, now.plusSeconds(leaseSeconds));
        });
        return next;
    }

    @Transactional
    public int extendLeases(String workerId) {
        Instant now = Instant.now();
        return jobRepository.extendLeases(
                workerId, JobStatus.RUNNING, now.plusSeconds(leaseSeconds), now);
    }

    @Transactional
    public boolean markCompleted(UUID jobId, String workerId) {
        return jobRepository.markCompleted(
                jobId, workerId, JobStatus.RUNNING, JobStatus.COMPLETED, Instant.now()) == 1;
    }

    @Transactional
    public boolean markFailed(UUID jobId, String workerId, String error) {
        return jobRepository.markFailed(
                jobId, workerId, JobStatus.RUNNING, JobStatus.FAILED, error, Instant.now()) == 1;
    }
    
    @Transactional
    public int reapExpiredLeases() {
        return jobRepository.reapExpired(
                JobStatus.PENDING,
                JobStatus.RUNNING,
                "Lease expired: worker stopped sending heartbeats",
                Instant.now());
    }
}