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
        int count = executionService.reapExpiredLeases();
        if (count > 0) {
            log.warn("Reaper returned {} job(s) with expired leases to PENDING", count);
        }
    }
}