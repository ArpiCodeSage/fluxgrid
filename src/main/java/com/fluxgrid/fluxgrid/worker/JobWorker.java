package com.fluxgrid.fluxgrid.worker;

import com.fluxgrid.fluxgrid.entity.Job;
import com.fluxgrid.fluxgrid.failure.FailureTriageService;
import com.fluxgrid.fluxgrid.service.JobExecutionService;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class JobWorker {

    private static final Logger log = LoggerFactory.getLogger(JobWorker.class);

    private final JobExecutionService executionService;
    private final FailureTriageService triageService;
    private final long simulatedWorkMs; //how long the simulated job can run(fake busy time, not total execution time)
    private final boolean enabled; //controls whether the worker is allowed to process jobs
    private final String workerId = "worker-" + UUID.randomUUID().toString().substring(0, 8);
    private final AtomicReference<UUID> currentJobId = new AtomicReference<>();

    public JobWorker(JobExecutionService executionService,
                     FailureTriageService triageService,
                     @Value("${fluxgrid.worker.simulated-work-ms:3000}") long simulatedWorkMs,
                     @Value("${fluxgrid.worker.enabled:true}") boolean enabled) {
        this.executionService = executionService;
        this.triageService = triageService;
        this.simulatedWorkMs = simulatedWorkMs;
        this.enabled = enabled;
        log.info("Worker {} created (enabled={})", workerId, enabled);
    }

    @Scheduled(fixedDelayString = "${fluxgrid.worker.poll-interval-ms:1000}")
    public void poll() {
        if (!enabled) {
            return;
        }
        Optional<Job> claimed = executionService.claimNext(workerId);
        if (claimed.isEmpty()) {
            return;
        }
        Job job = claimed.get();
        currentJobId.set(job.getId());
        try {
            runJob(job);
        } catch (Exception e) {
            log.error("{} could not record the result of job {}. The lease will run out and the reaper will requeue it",
                    workerId, job.getId(), e); //recovery fallback
        } finally {
            currentJobId.set(null);
        }
    }

    private void runJob(Job job) {
        log.info("{} claimed job {} ({}) attempt {}", workerId, job.getId(), job.getName(), job.getAttempts());

        try {
            simulateWork(job);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("{} was interrupted while running job {}. The lease will run out and the reaper will requeue it",
                    workerId, job.getId());
            return;
        } catch (Exception e) {
            triageService.handle(job, workerId, e);
            return;
        }

        boolean saved = executionService.markCompleted(job.getId(), workerId);
        log.info("{} finished job {} -> COMPLETED (saved={})", workerId, job.getId(), saved);
    }

    @Scheduled(fixedDelayString = "${fluxgrid.worker.heartbeat-interval-ms:10000}")
    public void heartbeat() {
        if (!enabled) {
            return;
        }
        UUID jobId = currentJobId.get();
        if (jobId == null) {
            return;
        }
        if (executionService.extendLease(jobId, workerId)) {
            log.info("{} heartbeat: extended the lease of job {}", workerId, jobId);
        } else {
            log.debug("{} heartbeat: no running lease to extend for job {}", workerId, jobId);
        }
    }

    // Test switches (words in the payload):
    //   slow = 20 seconds, long = 40 seconds, crashme = 2 minutes on the first try, then 3 seconds
    //   timeout, conn, oom, auth, bad, bug = fail with a realistic error
    //   flaky = timeout on attempts 1 and 2, works on attempt 3
    //   fail = fails with an unknown error
    private void simulateWork(Job job) throws Exception {
        String payload = job.getPayload() == null ? "" : job.getPayload();
        long workMs = simulatedWorkMs;
        if (payload.contains("crashme")) {
            workMs = job.getAttempts() <= 1 ? 120_000 : 3_000;
        } else if (payload.contains("long")) {
            workMs = 40_000;
        } else if (payload.contains("slow")) {
            workMs = 20_000;
        }
        Thread.sleep(workMs);//simulates a job taking time to execute

        if (payload.contains("timeout")) {
            throw new SocketTimeoutException("Read timed out");
        }
        if (payload.contains("conn")) {
            throw new ConnectException("Connection refused");
        }
        if (payload.contains("oom")) {
            throw new IllegalStateException("java.lang.OutOfMemoryError: Java heap space");
        }
        if (payload.contains("auth")) {
            throw new SecurityException(
                    "HTTP 401 Unauthorized: invalid api key sk-abcdefghijklmnopqrstuvwxyz123456");
        }
        if (payload.contains("bad")) {
            throw new IllegalArgumentException("Invalid input: field 'amount' must be a number");
        }
        if (payload.contains("bug")) {
            throw new NullPointerException("Cannot invoke \"String.length()\" because \"name\" is null");
        }
        if (payload.contains("flaky") && job.getAttempts() < 3) {
            throw new SocketTimeoutException("Read timed out (flaky, attempt " + job.getAttempts() + ")");
        }
        if (payload.contains("fail")) {
            throw new IllegalStateException("Simulated failure (attempt " + job.getAttempts() + ")");
        }
    }
}