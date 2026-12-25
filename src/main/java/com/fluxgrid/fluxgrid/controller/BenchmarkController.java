package com.fluxgrid.fluxgrid.controller;

import com.fluxgrid.fluxgrid.benchmark.BenchmarkReport;
import com.fluxgrid.fluxgrid.benchmark.BenchmarkService;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

//A dev tool. It only exists when the "benchmark" profile is on.
@RestController
@Profile("benchmark")
@RequestMapping("/api/benchmark")
public class BenchmarkController {

    private final BenchmarkService benchmarkService;

    public BenchmarkController(BenchmarkService benchmarkService) {
        this.benchmarkService = benchmarkService;
    }

    @PostMapping("/run")
    public BenchmarkReport run(@RequestParam(defaultValue = "4000") long delayMs,
                               @RequestParam(defaultValue = "3") int maxRetries) {
        return benchmarkService.run(delayMs, maxRetries);
    }
}