package com.fluxgrid.fluxgrid.failure;

import com.fluxgrid.fluxgrid.entity.Job;
import com.fluxgrid.fluxgrid.entity.JobStatus;
import com.fluxgrid.fluxgrid.repository.JobRepository;
import com.fluxgrid.fluxgrid.service.BackoffPolicy;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Applies a decision to the job(in the database) and saves the FailureRecord, in one short transaction. */
@Service
public class FailureOutcomeService {

    private final JobRepository jobRepository;
    private final FailureRecordRepository failureRecordRepository;
    private final BackoffPolicy backoffPolicy;

    public FailureOutcomeService(JobRepository jobRepository,
                                 FailureRecordRepository failureRecordRepository,
                                 BackoffPolicy backoffPolicy) {
        this.jobRepository = jobRepository;
        this.failureRecordRepository = failureRecordRepository;
        this.backoffPolicy = backoffPolicy;
    }

    /** @return true if the decision was applied, false if this worker no longer owned the job */
    @Transactional
    public boolean apply(Job job, String workerId, String errorMessage, String stackTraceTail,
                         Classification classification, FailureDecision decision) {
        Instant now = Instant.now();

        int rows = switch (decision.action()) {
            case RETRY -> jobRepository.markForRetry(job.getId(), workerId,
                    JobStatus.RUNNING, JobStatus.PENDING, errorMessage,
                    now.plus(backoffPolicy.delayFor(job.getAttempts())), now);
            case DEAD_LETTER -> jobRepository.markDeadLetter(job.getId(), workerId,
                    JobStatus.RUNNING, JobStatus.DEAD_LETTER, errorMessage, now);
            case PAUSE -> jobRepository.markHeld(job.getId(), workerId,
                    JobStatus.RUNNING, JobStatus.PAUSED, errorMessage, now);
            case ESCALATE -> jobRepository.markHeld(job.getId(), workerId,
                    JobStatus.RUNNING, JobStatus.ESCALATED, errorMessage, now);
        };

        boolean applied = rows == 1;
        String reason = applied
                ? decision.reason()
                : decision.reason() + " [NOT APPLIED: this worker no longer owns the job]";

        FailureRecord record = new FailureRecord(job.getId(), job.getAttempts(),
                errorMessage, stackTraceTail, classification);
        record.recordDecision(decision.action(), reason);
        failureRecordRepository.save(record);

        return applied;
    }
}