package com.fluxgrid.fluxgrid.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fluxgrid.fluxgrid.dto.DependencyResponseDTO;
import com.fluxgrid.fluxgrid.entity.Job;
import com.fluxgrid.fluxgrid.entity.JobDependency;
import com.fluxgrid.fluxgrid.entity.JobStatus;
import com.fluxgrid.fluxgrid.entity.JobType;
import com.fluxgrid.fluxgrid.exception.DependencyConflictException;
import com.fluxgrid.fluxgrid.exception.InvalidDependencyException;
import com.fluxgrid.fluxgrid.exception.JobNotFoundException;
import com.fluxgrid.fluxgrid.repository.JobDependencyRepository;
import com.fluxgrid.fluxgrid.repository.JobRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class JobDependencyServiceTest {

    @Mock
    JobRepository jobRepository;

    @Mock
    JobDependencyRepository dependencyRepository;

    private JobDependencyService service;

    private final UUID childId = UUID.randomUUID();
    private final UUID parentId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new JobDependencyService(jobRepository, dependencyRepository, new CycleDetector());
    }

    private Job pendingJob() {
        return new Job("x", JobType.EMAIL, "{}");
    }

    @Test
    void addDependency_savesWhenThereIsNoCycle() {
        when(jobRepository.findByIdForUpdate(childId)).thenReturn(Optional.of(pendingJob()));
        when(jobRepository.findById(parentId)).thenReturn(Optional.of(pendingJob()));
        when(dependencyRepository.findParentIdsByChildId(parentId)).thenReturn(List.of());
        when(dependencyRepository.save(any(JobDependency.class))).thenAnswer(inv -> inv.getArgument(0));

        DependencyResponseDTO result = service.addDependency(childId, parentId);

        assertEquals(parentId, result.parentId());
        assertEquals(childId, result.childId());
    }

    @Test
    void addDependency_rejectsACycleAndSavesNothing() {
        when(jobRepository.findByIdForUpdate(childId)).thenReturn(Optional.of(pendingJob()));
        when(jobRepository.findById(parentId)).thenReturn(Optional.of(pendingJob()));
        // the parent already waits for the child, so the new link would close a loop
        when(dependencyRepository.findParentIdsByChildId(parentId)).thenReturn(List.of(childId));

        assertThrows(DependencyConflictException.class, () -> service.addDependency(childId, parentId));
        verify(dependencyRepository, never()).save(any());
    }

    @Test
    void addDependency_rejectsAParentThatCanNeverComplete() {
        Job deadParent = pendingJob();
        deadParent.setStatus(JobStatus.DEAD_LETTER);
        when(jobRepository.findByIdForUpdate(childId)).thenReturn(Optional.of(pendingJob()));
        when(jobRepository.findById(parentId)).thenReturn(Optional.of(deadParent));

        assertThrows(DependencyConflictException.class, () -> service.addDependency(childId, parentId));
        verify(dependencyRepository, never()).save(any());
    }

    @Test
    void addDependency_rejectsSelfDependencyBeforeTouchingTheDatabase() {
        assertThrows(InvalidDependencyException.class, () -> service.addDependency(childId, childId));
        verifyNoInteractions(jobRepository, dependencyRepository); //because the self-dependency check happens at the top of the method
    }

    @Test
    void addDependency_throwsNotFoundWhenParentIsMissing() {
        when(jobRepository.findByIdForUpdate(childId)).thenReturn(Optional.of(pendingJob()));
        when(jobRepository.findById(parentId)).thenReturn(Optional.empty());

        assertThrows(JobNotFoundException.class, () -> service.addDependency(childId, parentId));
    }
}