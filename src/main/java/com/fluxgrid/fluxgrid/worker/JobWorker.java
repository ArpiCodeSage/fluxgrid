package com.fluxgrid.fluxgrid.worker;

import com.fluxgrid.fluxgrid.entity.Job;
import com.fluxgrid.fluxgrid.service.JobExecutionService;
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
    private final long simulatedWorkMs;//how long the worker should simulate processing a normal job
    private final String workerId = "worker-" + UUID.randomUUID().toString().substring(0, 8);

    public JobWorker(JobExecutionService executionService,
                     @Value("${fluxgrid.worker.simulated-work-ms:3000}") long simulatedWorkMs) {
        this.executionService = executionService;
        this.simulatedWorkMs = simulatedWorkMs;//fake busy time
        log.info("Worker started with id {}", workerId);
    }

    @Scheduled(fixedDelayString = "${fluxgrid.worker.poll-interval-ms:1000}")
    public void poll() {
        Optional<Job> claimed = executionService.claimNext(workerId);
        if (claimed.isEmpty()) {
            return;
        }
        Job job = claimed.get();
        log.info("{} claimed job {} ({})", workerId, job.getId(), job.getName());

        String error = null;
        try {
            simulateWork(job);
        } catch (InterruptedException e) { //happens when thread is sleeping
            Thread.currentThread().interrupt();
            error = "Worker interrupted";
        } catch (Exception e) {
            error = e.getClass().getSimpleName() + ": " + e.getMessage();
        }

        if (error == null) {
            boolean saved = executionService.markCompleted(job.getId(), workerId);
            log.info("{} finished job {} -> COMPLETED (saved={})", workerId, job.getId(), saved);
        } else {
            boolean saved = executionService.markFailed(job.getId(), workerId, truncate(error));
            log.info("{} finished job {} -> FAILED: {} (saved={})", workerId, job.getId(), error, saved);
        }
    }

    @Scheduled(fixedDelayString = "${fluxgrid.worker.heartbeat-interval-ms:10000}")
    public void heartbeat() {
        int extended = executionService.extendLeases(workerId);
        if (extended > 0) {
            log.info("{} heartbeat: extended {} lease(s)", workerId, extended);
        }
    }

    // Fake work/execution logic. Payload "slow" = 20 seconds, payload "fail" = throws an error.
    private void simulateWork(Job job) throws InterruptedException {
        String payload = job.getPayload() == null ? "" : job.getPayload();
        long workMs = simulatedWorkMs;//fake busy time
        if (payload.contains("long")) {
            workMs = 120_000;
        } else if (payload.contains("slow")) {
            workMs = 20_000;
        }        
        Thread.sleep(workMs);
        if (payload.contains("fail")) {
            throw new IllegalStateException("Simulated failure");
        }
    }

    private String truncate(String text) {
        return text.length() <= 2000 ? text : text.substring(0, 2000);
    }
}