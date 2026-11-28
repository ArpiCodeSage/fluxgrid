package com.fluxgrid.fluxgrid.dto;

import java.util.UUID;

public record DependencyResponseDTO(UUID parentId, UUID childId) {
}