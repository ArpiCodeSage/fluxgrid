package com.fluxgrid.fluxgrid.service;

import com.fluxgrid.fluxgrid.entity.Job;
import com.fluxgrid.fluxgrid.entity.JobStatus;
import com.fluxgrid.fluxgrid.repository.JobRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobExecutionService {

    private static final Logger log = LoggerFactory.getLogger(JobExecutionService.class);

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
    public boolean extendLease(UUID jobId, String workerId) {
        Instant now = Instant.now();
        return jobRepository.extendLease(
                jobId, workerId, JobStatus.RUNNING, now.plusSeconds(leaseSeconds), now) == 1;
    }

    @Transactional
    public boolean markCompleted(UUID jobId, String workerId) {
        return jobRepository.markCompleted(
                jobId, workerId, JobStatus.RUNNING, JobStatus.COMPLETED, Instant.now()) == 1;
    }

    @Transactional
    public int reapExpiredLeases() {
        Instant now = Instant.now();

        int deadLettered = jobRepository.deadLetterExhaustedExpired(
                JobStatus.DEAD_LETTER, JobStatus.RUNNING,
                "Lease expired and no retries left", now);
        if (deadLettered > 0) {
            log.warn("Reaper moved {} job(s) to DEAD_LETTER (no retries left)", deadLettered);
        }

        return jobRepository.reapExpired(
                JobStatus.PENDING, JobStatus.RUNNING,
                "Lease expired: worker stopped sending heartbeats", now);
    }

       @Transactional
    public int cancelBlockedJobs() {
        int total = 0;
        for (int round = 0; round < 1000; round++) {
            int cancelled = jobRepository.cancelBlockedChildren();
            if (cancelled == 0) {
                break;
            }
            total += cancelled;
        }
        return total;
    }
}