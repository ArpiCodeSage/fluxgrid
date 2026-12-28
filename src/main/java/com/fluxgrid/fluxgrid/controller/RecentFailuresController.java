package com.fluxgrid.fluxgrid.controller;

import com.fluxgrid.fluxgrid.failure.FailureRecordService;
import com.fluxgrid.fluxgrid.failure.RecentFailureResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/failures")
public class RecentFailuresController {

    private final FailureRecordService failureRecordService;

    public RecentFailuresController(FailureRecordService failureRecordService) {
        this.failureRecordService = failureRecordService;
    }

    @GetMapping
    public List<RecentFailureResponse> recent(@RequestParam(defaultValue = "20") int size) {
        return failureRecordService.listRecent(size);
    }
}