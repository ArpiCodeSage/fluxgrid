package com.fluxgrid.fluxgrid.service;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.stereotype.Component;

@Component
public class CycleDetector {
    public boolean wouldCreateCycle(UUID childId, UUID parentId,
                                    Function<UUID, ? extends Collection<UUID>> parentsOf) {
        if (childId.equals(parentId)) {
            return true;
        }
        Deque<UUID> stack = new ArrayDeque<>();
        Set<UUID> visited = new HashSet<>();
        stack.push(parentId);

        while (!stack.isEmpty()) {
            UUID current = stack.pop();
            if (current.equals(childId)) {
                return true;
            }
            if (!visited.add(current)) {
                continue;
            }
            for (UUID next : parentsOf.apply(current)) {
                if (!visited.contains(next)) {
                    stack.push(next);
                }
            }
        }
        return false;
    }
}