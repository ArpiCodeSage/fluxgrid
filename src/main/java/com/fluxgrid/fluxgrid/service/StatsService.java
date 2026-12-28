package com.fluxgrid.fluxgrid.service;

import com.fluxgrid.fluxgrid.dto.StatsResponse;
import com.fluxgrid.fluxgrid.entity.JobStatus;
import com.fluxgrid.fluxgrid.repository.JobRepository;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StatsService {

    private final JobRepository jobRepository;

    public StatsService(JobRepository jobRepository) {
        this.jobRepository = jobRepository;
    }

    @Transactional(readOnly = true)
    public StatsResponse stats() {
        Map<JobStatus, Long> counts = new EnumMap<>(JobStatus.class);
        long total = 0;
        for (JobStatus status : JobStatus.values()) {
            long count = jobRepository.countByStatus(status);
            counts.put(status, count);
            total += count;
        }
        return new StatsResponse(counts, total);
    }
}