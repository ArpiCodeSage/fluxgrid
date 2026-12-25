package com.fluxgrid.fluxgrid.controller;

import com.fluxgrid.fluxgrid.exception.DependencyConflictException;
import com.fluxgrid.fluxgrid.exception.InvalidDependencyException;
import com.fluxgrid.fluxgrid.exception.JobNotCancellableException;
import com.fluxgrid.fluxgrid.exception.JobNotFoundException;
import com.fluxgrid.fluxgrid.exception.JobNotReplayableException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import com.fluxgrid.fluxgrid.exception.JobNotResumableException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> errors.put(e.getField(), e.getDefaultMessage()));

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Validation failed");
        problem.setProperty("errors", errors);
        return problem;
    }
    @ExceptionHandler(JobNotResumableException.class)
    public ProblemDetail handleNotResumable(JobNotResumableException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }
    @ExceptionHandler(JobNotFoundException.class)
    public ProblemDetail handleNotFound(JobNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(JobNotCancellableException.class)
    public ProblemDetail handleNotCancellable(JobNotCancellableException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(JobNotReplayableException.class)
    public ProblemDetail handleNotReplayable(JobNotReplayableException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(InvalidDependencyException.class)
    public ProblemDetail handleInvalidDependency(InvalidDependencyException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(DependencyConflictException.class)
    public ProblemDetail handleDependencyConflict(DependencyConflictException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }
}