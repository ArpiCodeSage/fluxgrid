package com.fluxgrid.fluxgrid.failure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fluxgrid.fluxgrid.entity.Job;
import com.fluxgrid.fluxgrid.entity.JobStatus;
import com.fluxgrid.fluxgrid.entity.JobType;
import com.fluxgrid.fluxgrid.repository.JobRepository;
import com.fluxgrid.fluxgrid.service.BackoffPolicy;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class FailureOutcomeServiceTest {

    @Mock
    JobRepository jobRepository;

    @Mock
    FailureRecordRepository failureRecordRepository;

    private FailureOutcomeService service;
    private Job job;
    private final UUID jobId = UUID.randomUUID();

    private final Classification classification = new Classification(
            FailureCategory.TRANSIENT, 0.9, "x", FailureAction.RETRY, ClassificationSource.LLM);

    @BeforeEach
    void setUp() {
        service = new FailureOutcomeService(jobRepository, failureRecordRepository,
                new BackoffPolicy(2000, 60000));
        job = new Job("x", JobType.EMAIL, "{}");
        ReflectionTestUtils.setField(job, "id", jobId);
        job.setAttempts(2);
    }

    private FailureRecord savedRecord() {
        ArgumentCaptor<FailureRecord> captor = ArgumentCaptor.forClass(FailureRecord.class);
        verify(failureRecordRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void retryPutsTheJobBackToPendingAndSavesTheRecord() {
        when(jobRepository.markForRetry(eq(jobId), eq("w1"), eq(JobStatus.RUNNING),
                eq(JobStatus.PENDING), eq("msg"), any(Instant.class), any(Instant.class))).thenReturn(1);

        boolean applied = service.apply(job, "w1", "msg", "tail", classification,
                new FailureDecision(FailureAction.RETRY, "because", false));

        assertTrue(applied);
        FailureRecord saved = savedRecord();
        assertEquals(jobId, saved.getJobId());
        assertEquals(2, saved.getAttempt());
        assertEquals(FailureAction.RETRY, saved.getDecidedAction());
        assertEquals("because", saved.getDecisionReason());
        assertEquals(ClassificationSource.LLM, saved.getSource());
    }

    @Test
    void deadLetterMovesTheJobToDeadLetter() {
        when(jobRepository.markDeadLetter(eq(jobId), eq("w1"), eq(JobStatus.RUNNING),
                eq(JobStatus.DEAD_LETTER), eq("msg"), any(Instant.class))).thenReturn(1);

        boolean applied = service.apply(job, "w1", "msg", "tail", classification,
                new FailureDecision(FailureAction.DEAD_LETTER, "no retries left", false));

        assertTrue(applied);
        assertEquals(FailureAction.DEAD_LETTER, savedRecord().getDecidedAction());
    }

    @Test
    void pauseMovesTheJobToPaused() {
        when(jobRepository.markHeld(eq(jobId), eq("w1"), eq(JobStatus.RUNNING),
                eq(JobStatus.PAUSED), eq("msg"), any(Instant.class))).thenReturn(1);

        boolean applied = service.apply(job, "w1", "msg", "tail", classification,
                new FailureDecision(FailureAction.PAUSE, "resource problem", false));

        assertTrue(applied);
        assertEquals(FailureAction.PAUSE, savedRecord().getDecidedAction());
    }

    @Test
    void escalateMovesTheJobToEscalated() {
        when(jobRepository.markHeld(eq(jobId), eq("w1"), eq(JobStatus.RUNNING),
                eq(JobStatus.ESCALATED), eq("msg"), any(Instant.class))).thenReturn(1);

        boolean applied = service.apply(job, "w1", "msg", "tail", classification,
                new FailureDecision(FailureAction.ESCALATE, "a human must look", true));

        assertTrue(applied);
        assertEquals(FailureAction.ESCALATE, savedRecord().getDecidedAction());
    }

    @Test
    void recordsThatTheDecisionWasNotAppliedWhenTheLeaseWasLost() {
        when(jobRepository.markHeld(any(), any(), any(), any(), any(), any())).thenReturn(0);

        boolean applied = service.apply(job, "w1", "msg", "tail", classification,
                new FailureDecision(FailureAction.ESCALATE, "a human must look", true));

        assertFalse(applied);
        assertTrue(savedRecord().getDecisionReason().contains("NOT APPLIED"));
    }
}