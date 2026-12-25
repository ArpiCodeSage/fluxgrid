package com.fluxgrid.fluxgrid.failure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RuleBasedClassifierTest {

    private final RuleBasedClassifier classifier = new RuleBasedClassifier();

    @Test
    void timeoutIsTransient() { //It checks whether a timeout is classified as TRANSIENT()
        Classification c = classifier.classify("java.net.SocketTimeoutException: Read timed out", null);
        assertEquals(FailureCategory.TRANSIENT, c.category());
        assertEquals(FailureAction.RETRY, c.recommendedAction());
        assertEquals(ClassificationSource.RULES, c.source());
        assertEquals(0.85, c.confidence(), 1e-9);
    }

    @Test
    void http503IsTransient() { //a server error status code indicating that the server is temporarily unable to handle a request
        Classification c = classifier.classify("HTTP 503 Service Unavailable", null);
        assertEquals(FailureCategory.TRANSIENT, c.category());
        assertEquals(0.85, c.confidence(), 1e-9);
    }

    @Test
    void outOfMemoryIsResource() {
        Classification c = classifier.classify("java.lang.OutOfMemoryError: Java heap space", null);
        assertEquals(FailureCategory.RESOURCE, c.category());
        assertEquals(FailureAction.PAUSE, c.recommendedAction());
        assertEquals(0.90, c.confidence(), 1e-9);
    }

    @Test
    void authErrorIsPermanent() {
        Classification c = classifier.classify("HTTP 401 Unauthorized", null);
        assertEquals(FailureCategory.PERMANENT, c.category());
        assertEquals(FailureAction.DEAD_LETTER, c.recommendedAction());
        assertEquals(0.90, c.confidence(), 1e-9);
    }

    @Test
    void connectionRefusedIsDependency() {
        Classification c = classifier.classify("java.net.ConnectException: Connection refused", null);
        assertEquals(FailureCategory.DEPENDENCY, c.category());
        assertEquals(FailureAction.RETRY, c.recommendedAction());
        assertEquals(0.80, c.confidence(), 1e-9);
    }

    @Test
    void badInputIsPermanent() {
        Classification c = classifier.classify(
                "java.lang.NumberFormatException: For input string: \"abc\"", null);
        assertEquals(FailureCategory.PERMANENT, c.category());
        assertEquals(0.80, c.confidence(), 1e-9);
    }

    @Test
    void nullPointerIsCodeBug() {
        Classification c = classifier.classify("java.lang.NullPointerException: x is null", null);
        assertEquals(FailureCategory.CODE_BUG, c.category());
        assertEquals(FailureAction.ESCALATE, c.recommendedAction());
        assertEquals(0.85, c.confidence(), 1e-9);
    }

    @Test
    void unknownErrorGetsLowConfidenceEscalate() {
        Classification c = classifier.classify("Something strange happened", null);
        assertEquals(FailureCategory.CODE_BUG, c.category());
        assertEquals(FailureAction.ESCALATE, c.recommendedAction());
        assertEquals(0.30, c.confidence(), 1e-9);
        assertEquals(ClassificationSource.RULES, c.source());
    }

    @Test
    void ambiguousErrorLosesConfidence() {
        // matches "connection refused" (DEPENDENCY) and "timeout" (TRANSIENT)
        Classification c = classifier.classify("Connection refused after timeout", null);
        assertEquals(FailureCategory.DEPENDENCY, c.category());
        assertEquals(0.55, c.confidence(), 1e-9);
    }

    @Test
    void twoRulesOfTheSameCategoryDoNotLoseConfidence() {
        // matches both the timeout rule and the HTTP rule, both TRANSIENT
        Classification c = classifier.classify("HTTP 504 Gateway Timeout", null);
        assertEquals(FailureCategory.TRANSIENT, c.category());
        assertEquals(0.85, c.confidence(), 1e-9);
    }

    @Test
    void readsTheStackTraceTailToo() {
        Classification c = classifier.classify("Job failed",
                "Caused by: java.lang.OutOfMemoryError: Java heap space");
        assertEquals(FailureCategory.RESOURCE, c.category());
    }

    @Test
    void nullInputsDoNotCrash() {
        Classification c = classifier.classify(null, null);
        assertEquals(FailureCategory.CODE_BUG, c.category());
        assertEquals(0.30, c.confidence(), 1e-9);
    }
}