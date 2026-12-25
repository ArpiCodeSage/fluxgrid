package com.fluxgrid.fluxgrid.failure;

// The raw answer we ask the LLM for. Every field is checked before we trust it. 
public record LlmVerdict(
        String category,
        Double confidence,
        String rootCause,
        String recommendedAction) {
}