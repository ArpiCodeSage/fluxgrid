package com.fluxgrid.fluxgrid.failure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import com.fluxgrid.fluxgrid.entity.Job;
import com.fluxgrid.fluxgrid.entity.JobType;
import java.net.SocketTimeoutException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FailureTriageServiceTest {

    @Mock
    FailureOutcomeService outcomeService;

    private final FailurePolicyEngine policy =
            new FailurePolicyEngine(0.75, "RETRY,DEAD_LETTER,PAUSE,ESCALATE");

    private FailureTriageService triage(LlmClient llm) {
        return new FailureTriageService(
                new FailureClassifierService(new RuleBasedClassifier(), llm, 2000),
                policy, outcomeService);
    }

    private Job job(int attempts) {
        Job job = new Job("x", JobType.EMAIL, "{}");
        job.setAttempts(attempts);
        return job;
    }

    private Classification capturedClassification() {
        ArgumentCaptor<Classification> captor = ArgumentCaptor.forClass(Classification.class);
        verify(outcomeService).apply(any(Job.class), eq("w1"), any(String.class), any(String.class),
                captor.capture(), any(FailureDecision.class));
        return captor.getValue();
    }

    @Test
    void usesTheLlmAnswerAndAppliesTheDecision() {
        FailureTriageService t = triage(prompt -> new LlmVerdict("TRANSIENT", 0.9, "network", "RETRY"));

        FailureDecision d = t.handle(job(1), "w1", new SocketTimeoutException("Read timed out"));

        assertEquals(FailureAction.RETRY, d.action());
        assertEquals(ClassificationSource.LLM, capturedClassification().source());
    }

    @Test
    void stillDecidesWhenTheLlmIsDown() {
        FailureTriageService t = triage(prompt -> {
            throw new IllegalStateException("LLM is down");
        });

        FailureDecision d = t.handle(job(1), "w1", new SocketTimeoutException("Read timed out"));

        assertEquals(FailureAction.RETRY, d.action());
        assertEquals(ClassificationSource.FALLBACK, capturedClassification().source());
    }

    @Test
    void secretsAreRemovedBeforeAnythingIsStored() {
        FailureTriageService t = triage(prompt -> new LlmVerdict("PERMANENT", 0.9, "x", "DEAD_LETTER"));

        t.handle(job(1), "w1",
                new SecurityException("login failed password=hunter2 for alice@example.com"));

        ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> tail = ArgumentCaptor.forClass(String.class);
        verify(outcomeService).apply(any(Job.class), eq("w1"), message.capture(), tail.capture(),
                any(Classification.class), any(FailureDecision.class));

        assertFalse(message.getValue().contains("hunter2"));
        assertFalse(message.getValue().contains("alice@example.com"));
        assertFalse(tail.getValue().contains("hunter2"));
        assertFalse(tail.getValue().contains("alice@example.com"));
        assertTrue(message.getValue().contains("SecurityException"));
    }

    @Test
    void deadLettersWhenRetriesAreUsedUp() {
        FailureTriageService t = triage(prompt -> new LlmVerdict("TRANSIENT", 0.9, "network", "RETRY"));

        FailureDecision d = t.handle(job(4), "w1", new SocketTimeoutException("Read timed out"));

        assertEquals(FailureAction.DEAD_LETTER, d.action());
    }

    @Test
    void escalatesACodeBugEvenIfTheLlmSaysRetry() {
        FailureTriageService t = triage(prompt -> new LlmVerdict("CODE_BUG", 0.95, "null value", "RETRY"));

        FailureDecision d = t.handle(job(1), "w1", new NullPointerException("x is null"));

        assertEquals(FailureAction.ESCALATE, d.action());
    }
}