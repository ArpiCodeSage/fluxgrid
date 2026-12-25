package com.fluxgrid.fluxgrid.failure;
import com.fluxgrid.fluxgrid.exception.JobNotFoundException;
import com.fluxgrid.fluxgrid.repository.JobRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FailureRecordService {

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
}