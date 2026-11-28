package com.fluxgrid.fluxgrid.worker;

import com.fluxgrid.fluxgrid.entity.Job;
import com.fluxgrid.fluxgrid.service.JobExecutionService;
import com.fluxgrid.fluxgrid.service.JobExecutionService.FailureOutcome;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class JobWorker {

    private static final Logger log = LoggerFactory.getLogger(JobWorker.class);

    private final JobExecutionService executionService;
    private final long simulatedWorkMs;
    private final boolean enabled;
    private final String workerId = "worker-" + UUID.randomUUID().toString().substring(0, 8);

    public JobWorker(JobExecutionService executionService,
                     @Value("${fluxgrid.worker.simulated-work-ms:3000}") long simulatedWorkMs,
                     @Value("${fluxgrid.worker.enabled:true}") boolean enabled) {
        this.executionService = executionService;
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
        log.info("{} claimed job {} ({}) attempt {}", workerId, job.getId(), job.getName(), job.getAttempts());

        String error = null;
        try {
            simulateWork(job);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            error = "Worker interrupted";
        } catch (Exception e) {
            error = e.getClass().getSimpleName() + ": " + e.getMessage();
        }

        if (error == null) {
            boolean saved = executionService.markCompleted(job.getId(), workerId);
            log.info("{} finished job {} -> COMPLETED (saved={})", workerId, job.getId(), saved);
        } else {
            FailureOutcome outcome = executionService.handleFailure(job, workerId, truncate(error));
            log.info("{} job {} failed ({}) -> {}", workerId, job.getId(), error, outcome);
        }
    }

    @Scheduled(fixedDelayString = "${fluxgrid.worker.heartbeat-interval-ms:10000}")
    public void heartbeat() {
        if (!enabled) {
            return;
        }
        int extended = executionService.extendLeases(workerId);
        if (extended > 0) { //one worker can have multiple running jobs
            log.info("{} heartbeat: extended {} lease(s)", workerId, extended);
        }
    }

    // Test switches (payload text):
    //   slow     = 20 seconds        long    = 40 seconds
    //   crashme  = 2 minutes on the first try, 3 seconds after that
    //   fail     = always fails      flaky   = fails on attempts 1 and 2, works on 3
    private void simulateWork(Job job) throws InterruptedException {
        String payload = job.getPayload() == null ? "" : job.getPayload();
        long workMs = simulatedWorkMs;
        if (payload.contains("crashme")) {
            workMs = job.getAttempts() <= 1 ? 120_000 : 3_000;
        } else if (payload.contains("long")) {
            workMs = 40_000;
        } else if (payload.contains("slow")) {
            workMs = 20_000;
        }
        Thread.sleep(workMs);

        if (payload.contains("fail")) {
            throw new IllegalStateException("Simulated failure (attempt " + job.getAttempts() + ")");
        }
        if (payload.contains("flaky") && job.getAttempts() < 3) {
            throw new IllegalStateException("Flaky failure (attempt " + job.getAttempts() + ")");
        }
    }

    private String truncate(String text) {
        return text.length() <= 2000 ? text : text.substring(0, 2000);
    }
}