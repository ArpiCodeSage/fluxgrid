package com.fluxgrid.fluxgrid.failure;

import com.fluxgrid.fluxgrid.exception.JobNotFoundException;
import com.fluxgrid.fluxgrid.repository.JobRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FailureRecordService {

    private static final int MAX_RECENT = 100;

    private final FailureRecordRepository failureRecordRepository;
    private final JobRepository jobRepository;

    public FailureRecordService(FailureRecordRepository failureRecordRepository,
                                JobRepository jobRepository) {
        this.failureRecordRepository = failureRecordRepository;
        this.jobRepository = jobRepository;
    }

    @Transactional(readOnly = true)
    public List<FailureRecordResponse> listForJob(UUID jobId) {
        if (!jobRepository.existsById(jobId)) {
            throw new JobNotFoundException(jobId);
        }
        return failureRecordRepository.findByJobIdOrderByCreatedAtAsc(jobId).stream()
                .map(FailureRecordResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RecentFailureResponse> listRecent(int size) {
        int safeSize = Math.min(Math.max(size, 1), MAX_RECENT);//so that existing number of records stay between 1 and 100 
        List<FailureRecord> records = failureRecordRepository
                .findAll(PageRequest.of(0, safeSize, Sort.by(Sort.Direction.DESC, "createdAt")))
                .getContent();

        Set<UUID> jobIds = records.stream().map(FailureRecord::getJobId).collect(Collectors.toSet());
        Map<UUID, String> names = new HashMap<>();
        jobRepository.findAllById(jobIds).forEach(job -> names.put(job.getId(), job.getName()));

        return records.stream()
                .map(r -> RecentFailureResponse.from(r, names.getOrDefault(r.getJobId(), "(deleted job)")))
                .toList();
    }
}