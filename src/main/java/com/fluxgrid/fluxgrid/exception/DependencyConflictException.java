package com.fluxgrid.fluxgrid.exception;

public class DependencyConflictException extends RuntimeException {
    public DependencyConflictException(String message) {
        super(message);
    }
}