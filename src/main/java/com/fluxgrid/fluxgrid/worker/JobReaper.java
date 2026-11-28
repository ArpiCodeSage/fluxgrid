package com.fluxgrid.fluxgrid.worker;

import com.fluxgrid.fluxgrid.service.JobExecutionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class JobReaper {

    private static final Logger log = LoggerFactory.getLogger(JobReaper.class);

    private final JobExecutionService executionService;

    public JobReaper(JobExecutionService executionService) {
        this.executionService = executionService;
    }

    @Scheduled(fixedDelayString = "${fluxgrid.worker.reaper-interval-ms:10000}")
    public void reap() {
        int reaped = executionService.reapExpiredLeases();
        if (reaped > 0) {
            log.warn("Reaper returned {} job(s) with expired leases to PENDING", reaped);
        }

        int cancelled = executionService.cancelBlockedJobs();
        if (cancelled > 0) {
            log.warn("Cancelled {} job(s) because a job they depend on failed or was cancelled", cancelled);
        }
    }
}