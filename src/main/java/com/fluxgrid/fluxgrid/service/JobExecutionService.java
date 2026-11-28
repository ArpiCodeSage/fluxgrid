package com.fluxgrid.fluxgrid.service;

import com.fluxgrid.fluxgrid.entity.Job;
import com.fluxgrid.fluxgrid.entity.JobStatus;
import com.fluxgrid.fluxgrid.repository.JobRepository;
import java.time.Duration;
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

    public enum FailureOutcome {
        RETRY_SCHEDULED, DEAD_LETTERED, NOT_SAVED
    }

    private static final Logger log = LoggerFactory.getLogger(JobExecutionService.class);

    private final JobRepository jobRepository;
    private final BackoffPolicy backoffPolicy;
    private final long leaseSeconds;

    public JobExecutionService(JobRepository jobRepository,
                               BackoffPolicy backoffPolicy,
                               @Value("${fluxgrid.worker.lease-seconds:30}") long leaseSeconds) {
        this.jobRepository = jobRepository;
        this.backoffPolicy = backoffPolicy;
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
    public FailureOutcome handleFailure(Job job, String workerId, String error) {
        Instant now = Instant.now();

        if (job.getAttempts() <= job.getMaxRetries()) {
            Duration delay = backoffPolicy.delayFor(job.getAttempts());
            int rows = jobRepository.markForRetry(job.getId(), workerId,
                    JobStatus.RUNNING, JobStatus.PENDING, error, now.plus(delay), now);
            if (rows == 1) {
                log.info("Job {} failed on attempt {} of {}. Retry in {} ms",
                        job.getId(), job.getAttempts(), job.getMaxRetries() + 1, delay.toMillis());
                return FailureOutcome.RETRY_SCHEDULED;
            }
            return FailureOutcome.NOT_SAVED;
        }

        int rows = jobRepository.markDeadLetter(job.getId(), workerId,
                JobStatus.RUNNING, JobStatus.DEAD_LETTER, error, now);
        if (rows == 1) {
            log.warn("Job {} used all {} attempts and moved to DEAD_LETTER",
                    job.getId(), job.getMaxRetries() + 1);
            return FailureOutcome.DEAD_LETTERED;
        }
        return FailureOutcome.NOT_SAVED;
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
        return jobRepository.cancelBlockedChildren();
    }
}