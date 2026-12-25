package com.fluxgrid.fluxgrid.controller;

import com.fluxgrid.fluxgrid.failure.FailureRecordResponse;
import com.fluxgrid.fluxgrid.failure.FailureRecordService;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs")
public class FailureRecordController {

    private final FailureRecordService failureRecordService;

    public FailureRecordController(FailureRecordService failureRecordService) {
        this.failureRecordService = failureRecordService;
    }

    @GetMapping("/{id}/failures")
    public List<FailureRecordResponse> listFailures(@PathVariable UUID id) {
        return failureRecordService.listForJob(id);
    }
}