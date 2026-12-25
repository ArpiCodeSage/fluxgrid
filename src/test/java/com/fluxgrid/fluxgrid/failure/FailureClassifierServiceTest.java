package com.fluxgrid.fluxgrid.failure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class FailureClassifierServiceTest {

    private static final String TIMEOUT_ERROR = "java.net.SocketTimeoutException: Read timed out";

    private FailureClassifierService service(LlmClient client) {
        return new FailureClassifierService(new RuleBasedClassifier(), client, 2000);
    }

    private void assertFellBack(Classification c, FailureClassifierService s) {
        assertEquals(ClassificationSource.FALLBACK, c.source());
        assertEquals(FailureCategory.TRANSIENT, c.category()); // the rules read "Read timed out"
        assertEquals(1, s.fallbackCount());
    }

    @Test
    void usesTheLlmAnswerWhenItIsValid() {
        FailureClassifierService s = service(
                instructions -> new LlmVerdict("PERMANENT", 0.93, "Bad credentials", "DEAD_LETTER"));

        Classification c = s.classify(TIMEOUT_ERROR, null);

        assertEquals(ClassificationSource.LLM, c.source());
        assertEquals(FailureCategory.PERMANENT, c.category());
        assertEquals(0.93, c.confidence(), 1e-9);
        assertEquals(FailureAction.DEAD_LETTER, c.recommendedAction());
        assertEquals("Bad credentials", c.rootCause());
        assertEquals(0, s.fallbackCount());
    }

    @Test
    void acceptsLowercaseCategoryAndMissingOptionalFields() {
        FailureClassifierService s = service(
                instructions -> new LlmVerdict(" transient ", 0.8, null, null));

        Classification c = s.classify(TIMEOUT_ERROR, null);

        assertEquals(ClassificationSource.LLM, c.source());
        assertEquals(FailureCategory.TRANSIENT, c.category());
        assertEquals("", c.rootCause());
        assertNull(c.recommendedAction());
    }

    @Test
    void fallsBackWhenTheLlmThrows() {
        FailureClassifierService s = service(instructions -> {
            throw new IllegalStateException("LLM is down");
        });
        assertFellBack(s.classify(TIMEOUT_ERROR, null), s);
    }

    @Test
    void fallsBackWhenTheCategoryIsUnknown() {
        FailureClassifierService s = service(
                instructions -> new LlmVerdict("BANANA", 0.9, "x", "RETRY"));
        assertFellBack(s.classify(TIMEOUT_ERROR, null), s);
    }

    @Test
    void fallsBackWhenTheActionIsUnknown() {
        FailureClassifierService s = service(
                instructions -> new LlmVerdict("TRANSIENT", 0.9, "x", "NUKE"));
        assertFellBack(s.classify(TIMEOUT_ERROR, null), s);
    }

    @Test
    void fallsBackWhenConfidenceIsOutOfRange() {
        FailureClassifierService s = service(
                instructions -> new LlmVerdict("TRANSIENT", 1.5, "x", "RETRY"));
        assertFellBack(s.classify(TIMEOUT_ERROR, null), s);
    }

    @Test
    void fallsBackWhenTheLlmReturnsNothing() {
        FailureClassifierService s = service(instructions -> null);
        assertFellBack(s.classify(TIMEOUT_ERROR, null), s);
    }

    @Test
    void fallsBackWhenTheLlmIsTooSlow() {
        FailureClassifierService s = new FailureClassifierService(new RuleBasedClassifier(),
                instructions -> {
                    Thread.sleep(1000);
                    return new LlmVerdict("PERMANENT", 0.9, "x", "DEAD_LETTER");
                }, 100);

        assertFellBack(s.classify(TIMEOUT_ERROR, null), s);
    }

    @Test
    void secretsNeverReachTheLlm() {
        AtomicReference<String> seen = new AtomicReference<>();
        FailureClassifierService s = service(instructions -> {
            seen.set(instructions);
            return new LlmVerdict("PERMANENT", 0.9, "x", "DEAD_LETTER");
        });

        s.classify("Auth failed: password=hunter2 for alice@example.com", "token=abc123def456");

        assertFalse(seen.get().contains("hunter2"));
        assertFalse(seen.get().contains("alice@example.com"));
        assertFalse(seen.get().contains("abc123def456"));
        assertTrue(seen.get().contains("[REDACTED"));
    }

    @Test
    void veryLongErrorsAreCutBeforeTheyAreSent() {
        AtomicReference<String> seen = new AtomicReference<>();
        FailureClassifierService s = service(instructions -> {
            seen.set(instructions);
            return new LlmVerdict("TRANSIENT", 0.9, "x", "RETRY");
        });

        s.classify("x".repeat(100_000), "y".repeat(100_000));

        assertTrue(seen.get().length() < 5000, "length was " + seen.get().length());
    }
}