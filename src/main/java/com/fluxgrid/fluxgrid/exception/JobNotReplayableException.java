package com.fluxgrid.fluxgrid.exception;

import com.fluxgrid.fluxgrid.entity.JobStatus;
import java.util.UUID;

public class JobNotReplayableException extends RuntimeException {
    public JobNotReplayableException(UUID id, JobStatus current) {
        super("Job " + id + " cannot be replayed because its status is " + current
                + " (only DEAD_LETTER jobs can be replayed)");
    }
}