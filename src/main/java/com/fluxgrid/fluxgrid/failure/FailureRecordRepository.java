package com.fluxgrid.fluxgrid.failure;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FailureRecordRepository extends JpaRepository<FailureRecord, UUID> {

    List<FailureRecord> findByJobIdOrderByCreatedAtAsc(UUID jobId);
}