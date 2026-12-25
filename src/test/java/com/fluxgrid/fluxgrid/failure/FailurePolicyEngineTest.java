package com.fluxgrid.fluxgrid.failure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FailurePolicyEngineTest {

    private final FailurePolicyEngine engine =
            new FailurePolicyEngine(0.75, "RETRY,DEAD_LETTER,PAUSE,ESCALATE");

    private Classification c(FailureCategory category, double confidence, FailureAction recommended) {
        return new Classification(category, confidence, "test", recommended, ClassificationSource.LLM);
    }

    @Test
    void retriesATransientFailureWhileRetriesRemain() {
        FailureDecision d = engine.decide(c(FailureCategory.TRANSIENT, 0.9, FailureAction.RETRY), 1, 3);
        assertEquals(FailureAction.RETRY, d.action());
        assertFalse(d.requiresApproval());
    }

    @Test
    void lastAllowedAttemptStillRetries() {
        // maxRetries 3 means 4 runs in total, so after attempt 3 one more try is allowed
        FailureDecision d = engine.decide(c(FailureCategory.TRANSIENT, 0.9, FailureAction.RETRY), 3, 3);
        assertEquals(FailureAction.RETRY, d.action());
    }

    @Test
    void deadLettersWhenRetriesAreUsedUp() {
        FailureDecision d = engine.decide(c(FailureCategory.TRANSIENT, 0.9, FailureAction.RETRY), 4, 3);
        assertEquals(FailureAction.DEAD_LETTER, d.action());
    }

    @Test
    void ignoresALowConfidenceRecommendation() { //Checks whether the engine ignores an unreliable LLM recommendation
        FailureDecision d = engine.decide(c(FailureCategory.TRANSIENT, 0.5, FailureAction.DEAD_LETTER), 1, 3);
        assertEquals(FailureAction.RETRY, d.action());
        assertFalse(d.requiresApproval());
    }

    @Test
    void escalatesWhenTheModelWantsToGiveUpOnARetryableJob() { //Checks what happens when the LLM recommends abandoning a job(with high confidence) that is classified as retryable
        FailureDecision d = engine.decide(c(FailureCategory.TRANSIENT, 0.9, FailureAction.DEAD_LETTER), 1, 3);
        assertEquals(FailureAction.ESCALATE, d.action());
        assertTrue(d.requiresApproval());
    }

    @Test
    void neverRetriesAPermanentFailure() {
        FailureDecision d = engine.decide(c(FailureCategory.PERMANENT, 0.9, FailureAction.RETRY), 1, 3);
        assertEquals(FailureAction.DEAD_LETTER, d.action());
    }

    @Test
    void neverRetriesACodeBug() {
        FailureDecision d = engine.decide(c(FailureCategory.CODE_BUG, 0.9, FailureAction.RETRY), 1, 3);
        assertEquals(FailureAction.ESCALATE, d.action());
        assertFalse(d.requiresApproval());
    }

    @Test
    void pausesAResourceFailureByDefault() {
        FailureDecision d = engine.decide(c(FailureCategory.RESOURCE, 0.9, null), 1, 3);
        assertEquals(FailureAction.PAUSE, d.action());
    }

    @Test
    void followsASafeRecommendationThatDiffersFromTheDefault() {
        FailureDecision d = engine.decide(c(FailureCategory.TRANSIENT, 0.9, FailureAction.PAUSE), 1, 3);
        assertEquals(FailureAction.PAUSE, d.action());
    }

    @Test
    void usesTheDefaultWhenThereIsNoRecommendation() {
        FailureDecision d = engine.decide(c(FailureCategory.PERMANENT, 0.9, null), 1, 3);
        assertEquals(FailureAction.DEAD_LETTER, d.action());
    }

    @Test
    void anActionOffTheAllowListBecomesEscalate() {
        FailurePolicyEngine strict = new FailurePolicyEngine(0.75, "RETRY,DEAD_LETTER");
        FailureDecision d = strict.decide(c(FailureCategory.RESOURCE, 0.9, FailureAction.PAUSE), 1, 3);
        assertEquals(FailureAction.ESCALATE, d.action());
    }

    @Test
    void escalateIsAlwaysAllowed() {
        FailurePolicyEngine strict = new FailurePolicyEngine(0.75, "RETRY");
        FailureDecision d = strict.decide(c(FailureCategory.CODE_BUG, 0.9, null), 1, 3);
        assertEquals(FailureAction.ESCALATE, d.action());
    }

    @Test
    void aWrongActionNameInTheConfigFailsAtStartup() {
        assertThrows(IllegalArgumentException.class,
                () -> new FailurePolicyEngine(0.75, "RETRY,BANANA"));
    }
}