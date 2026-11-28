package com.fluxgrid.fluxgrid.controller;

import com.fluxgrid.fluxgrid.dto.DependencyResponseDTO;
import com.fluxgrid.fluxgrid.service.JobDependencyService;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs")
public class JobDependencyController {

    private final JobDependencyService dependencyService;

    public JobDependencyController(JobDependencyService dependencyService) {
        this.dependencyService = dependencyService;
    }

    @PostMapping("/{id}/depends-on/{parentId}")
    public ResponseEntity<DependencyResponseDTO> addDependency(@PathVariable UUID id,
                                                                @PathVariable UUID parentId) {
        DependencyResponseDTO created = dependencyService.addDependency(id, parentId);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{id}/dependencies")
    public List<DependencyResponseDTO> listDependencies(@PathVariable UUID id) {
        return dependencyService.listDependencies(id);
    }
}