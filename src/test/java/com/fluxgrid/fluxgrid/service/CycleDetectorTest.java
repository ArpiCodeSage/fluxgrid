package com.fluxgrid.fluxgrid.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CycleDetectorTest {

    private final CycleDetector detector = new CycleDetector();

    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();
    private final UUID c = UUID.randomUUID();
    private final UUID d = UUID.randomUUID();

    // graph: job -> the jobs it already waits for
    private boolean wouldCycle(Map<UUID, List<UUID>> graph, UUID child, UUID parent) {
        return detector.wouldCreateCycle(child, parent, id -> graph.getOrDefault(id, List.of()));
    }

    @Test
    void selfDependencyIsACycle() {
        assertTrue(wouldCycle(new HashMap<>(), a, a));
    }

    @Test
    void twoJobCycleIsFound() {
        Map<UUID, List<UUID>> graph = new HashMap<>();
        graph.put(a, List.of(b)); // a waits for b
        assertTrue(wouldCycle(graph, b, a)); // b waits for a: cycle
    }

    @Test
    void longerCycleIsFound() {
        Map<UUID, List<UUID>> graph = new HashMap<>();
        graph.put(a, List.of(b)); // a waits for b
        graph.put(b, List.of(c)); // b waits for c
        assertTrue(wouldCycle(graph, c, a)); // c waits for a: cycle
    }

    @Test
    void diamondIsNotACycle() {
        Map<UUID, List<UUID>> graph = new HashMap<>();
        graph.put(b, List.of(a));
        graph.put(c, List.of(a));
        graph.put(d, List.of(b, c)); // d waits for b and c, both wait for a
        UUID e = UUID.randomUUID();
        assertFalse(wouldCycle(graph, e, d));
        assertFalse(wouldCycle(graph, d, a));
    }

    @Test
    void unrelatedJobsAreNotACycle() {
        Map<UUID, List<UUID>> graph = new HashMap<>();
        graph.put(b, List.of(a));
        assertFalse(wouldCycle(graph, d, c));
        assertFalse(wouldCycle(graph, c, b));
    }

    @Test
    void veryLongChainDoesNotOverflowTheStack() {
        int n = 50_000;
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            ids.add(UUID.randomUUID());
        }
        Map<UUID, List<UUID>> graph = new HashMap<>();
        for (int i = 0; i < n - 1; i++) {
            graph.put(ids.get(i), List.of(ids.get(i + 1))); // job i waits for job i+1
        }
        assertTrue(wouldCycle(graph, ids.get(n - 1), ids.get(0))); // closes the loop aka creates a cycle
        assertFalse(wouldCycle(graph, ids.get(0), ids.get(n - 1))); // no loop aka no cycle
    }
}