package com.fluxgrid.fluxgrid.repository;

import com.fluxgrid.fluxgrid.entity.Job;
import com.fluxgrid.fluxgrid.entity.JobDependency;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import java.util.Optional;

public interface JobDependencyRepository extends JpaRepository<JobDependency, UUID> {

    boolean existsByParentIdAndChildId(UUID parentId, UUID childId);

    List<JobDependency> findByChildId(UUID childId);

    @Query("SELECT d.parentId FROM JobDependency d WHERE d.childId = :childId")
    List<UUID> findParentIdsByChildId(@Param("childId") UUID childId);

    // Only one transaction at a time may change dependencies. The lock lasts until commit.
    @Modifying
    @Query(value = "LOCK TABLE job_dependencies IN SHARE ROW EXCLUSIVE MODE", nativeQuery = true)
    void lockDependencyTable();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT j FROM Job j WHERE j.id = :id")
    Optional<Job> findByIdForUpdate(@Param("id") UUID id);
}