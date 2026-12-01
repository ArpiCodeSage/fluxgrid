package com.fluxgrid.fluxgrid.failure;

public enum FailureAction {
    RETRY,
    DEAD_LETTER,
    PAUSE,
    ESCALATE
}