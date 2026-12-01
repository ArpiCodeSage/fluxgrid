package com.fluxgrid.fluxgrid.failure;

public enum FailureCategory {
    TRANSIENT(FailureAction.RETRY), //enum constants with constructor arguments
    PERMANENT(FailureAction.DEAD_LETTER),
    RESOURCE(FailureAction.PAUSE),
    DEPENDENCY(FailureAction.RETRY),
    CODE_BUG(FailureAction.ESCALATE);

    private final FailureAction defaultAction;

    FailureCategory(FailureAction defaultAction) { //purpose: give every failure category a predefined default action : When Java creates each enum constant, it automatically calls this constructor with the corresponding argument.
        this.defaultAction = defaultAction;
    }

    public FailureAction defaultAction() {
        return defaultAction;
    }
}