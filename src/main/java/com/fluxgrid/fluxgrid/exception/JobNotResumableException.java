package com.fluxgrid.fluxgrid.exception;

import com.fluxgrid.fluxgrid.entity.JobStatus;
import java.util.UUID;

public class JobNotResumableException extends RuntimeException {
    public JobNotResumableException(UUID id, JobStatus current) {
        super("Job " + id + " cannot be resumed because its status is " + current
                + " (only PAUSED or ESCALATED jobs can be resumed)");
    }
}