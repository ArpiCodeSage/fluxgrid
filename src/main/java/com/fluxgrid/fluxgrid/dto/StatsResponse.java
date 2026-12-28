package com.fluxgrid.fluxgrid.dto;

import com.fluxgrid.fluxgrid.entity.JobStatus;
import java.util.Map;

public record StatsResponse(Map<JobStatus, Long> jobsByStatus, long total) {
}