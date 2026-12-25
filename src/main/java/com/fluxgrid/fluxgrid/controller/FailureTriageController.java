package com.fluxgrid.fluxgrid.controller;

import com.fluxgrid.fluxgrid.failure.Classification;
import com.fluxgrid.fluxgrid.failure.FailureClassifierService;
import com.fluxgrid.fluxgrid.failure.FailureDecision;
import com.fluxgrid.fluxgrid.failure.FailurePolicyEngine;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/triage")
public class FailureTriageController {

    public record ClassifyRequest(
            @NotBlank @Size(max = 20000) String errorMessage,
            @Size(max = 20000) String stackTraceTail,
            @Min(1) Integer attempts,
            @Min(0) Integer maxRetries) {
    }

    public record TriageResult(Classification classification, FailureDecision decision) {
    }

    private final FailureClassifierService classifierService;
    private final FailurePolicyEngine policyEngine;

    public FailureTriageController(FailureClassifierService classifierService,
                                   FailurePolicyEngine policyEngine) {
        this.classifierService = classifierService;
        this.policyEngine = policyEngine;
    }

    @PostMapping("/classify")
    public TriageResult classify(@Valid @RequestBody ClassifyRequest request) {
        Classification classification =
                classifierService.classify(request.errorMessage(), request.stackTraceTail());
        int attempts = request.attempts() == null ? 1 : request.attempts();
        int maxRetries = request.maxRetries() == null ? 3 : request.maxRetries();
        return new TriageResult(classification, policyEngine.decide(classification, attempts, maxRetries));
    }
}