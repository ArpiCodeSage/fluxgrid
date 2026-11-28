package com.fluxgrid.fluxgrid.service;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BackoffPolicyTest {

    private final BackoffPolicy policy = new BackoffPolicy(2000, 60000);

    @Test
    void delayGrowsAndStaysInsideItsRange() {
        long[] fullDelays = {2000, 4000, 8000, 16000, 32000};
        for (int attempt = 1; attempt <= 5; attempt++) {
            long full = fullDelays[attempt - 1];
            for (int i = 0; i < 1000; i++) {
                long millis = policy.delayFor(attempt).toMillis();
                assertTrue(millis >= full / 2 && millis <= full,
                        "attempt " + attempt + " gave " + millis + " ms");
            }
        }
    }

    @Test
    void delayNeverPassesTheCap() {
        for (int attempt = 1; attempt <= 100; attempt++) {
            for (int i = 0; i < 200; i++) {
                long millis = policy.delayFor(attempt).toMillis();
                assertTrue(millis <= 60000, "attempt " + attempt + " gave " + millis + " ms");
            }
        }
    }

    @Test
    void jitterReallyVaries() {
        Set<Long> seen = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            seen.add(policy.delayFor(5).toMillis());
        }
        assertTrue(seen.size() > 1, "all 100 delays were identical");
    }
}