package com.fluxgrid.fluxgrid.service;

import com.fluxgrid.fluxgrid.dto.DependencyResponseDTO;
import com.fluxgrid.fluxgrid.entity.Job;
import com.fluxgrid.fluxgrid.entity.JobDependency;
import com.fluxgrid.fluxgrid.entity.JobStatus;
import com.fluxgrid.fluxgrid.exception.DependencyConflictException;
import com.fluxgrid.fluxgrid.exception.InvalidDependencyException;
import com.fluxgrid.fluxgrid.exception.JobNotFoundException;
import com.fluxgrid.fluxgrid.repository.JobDependencyRepository;
import com.fluxgrid.fluxgrid.repository.JobRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobDependencyService {

    private final JobRepository jobRepository;
    private final JobDependencyRepository dependencyRepository;
    private final CycleDetector cycleDetector;

    public JobDependencyService(JobRepository jobRepository,
                                JobDependencyRepository dependencyRepository,
                                CycleDetector cycleDetector) {
        this.jobRepository = jobRepository;
        this.dependencyRepository = dependencyRepository;
        this.cycleDetector = cycleDetector;
    }

    @Transactional
    public DependencyResponseDTO addDependency(UUID childId, UUID parentId) {
        if (childId.equals(parentId)) {
            throw new InvalidDependencyException("A job cannot depend on itself");
        }

        // One dependency change at a time, so two requests cannot make a cycle together.
        dependencyRepository.lockDependencyTable();

        // Lock the child row so no worker can claim it while we change its dependencies.
        Job child = jobRepository.findByIdForUpdate(childId) //because dependencies can only be applied to jobs that are still pending
                .orElseThrow(() -> new JobNotFoundException(childId));
        Job parent = jobRepository.findById(parentId)
                .orElseThrow(() -> new JobNotFoundException(parentId));

        if (child.getStatus() != JobStatus.PENDING) {
            throw new DependencyConflictException("Job " + childId + " is " + child.getStatus()
                    + ". Dependencies can only be added to PENDING jobs");
        }

        if (parent.getStatus() == JobStatus.DEAD_LETTER || parent.getStatus() == JobStatus.CANCELLED) {
            throw new DependencyConflictException("Job " + parentId + " is " + parent.getStatus()
                    + " and can never complete");
        }

        if (dependencyRepository.existsByParentIdAndChildId(parentId, childId)) {
            throw new DependencyConflictException("This dependency already exists");
        }

        if (cycleDetector.wouldCreateCycle(childId, parentId,
                dependencyRepository::findParentIdsByChildId)) //calls method reference. if we directly called dependencyrepo.method then it would have strated executing inside the argument and pass a List<UUID> instead
                {
            throw new DependencyConflictException("Adding this dependency would create a cycle: job "
                    + parentId + " already waits (directly or indirectly) for job " + childId);
        }

        JobDependency saved = dependencyRepository.save(new JobDependency(parentId, childId));
        return new DependencyResponseDTO(saved.getParentId(), saved.getChildId());
    }

    @Transactional(readOnly = true)
    public List<DependencyResponseDTO> listDependencies(UUID childId) {
        if (!jobRepository.existsById(childId)) {
            throw new JobNotFoundException(childId);
        }
        return dependencyRepository.findByChildId(childId).stream()
                .map(d -> new DependencyResponseDTO(d.getParentId(), d.getChildId())) //childId is fixed for the entire query so we can just write childId instead
                .toList();
    }
}