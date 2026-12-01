package com.fluxgrid.fluxgrid.failure;

public record FailureDecision(FailureAction action, String reason, boolean requiresApproval) {
}