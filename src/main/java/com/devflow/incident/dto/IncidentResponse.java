package com.devflow.incident.dto;

import com.devflow.incident.model.Incident;
import com.devflow.incident.model.IncidentSeverity;
import com.devflow.incident.model.IncidentStatus;

import java.time.Instant;
import java.util.UUID;

public record IncidentResponse(
        UUID id,
        String title,
        String description,
        String serviceName,
        String errorMessage,
        IncidentSeverity severity,
        IncidentStatus status,
        String owner,
        String resolutionNotes,
        Instant createdAt,
        Instant updatedAt,
        Instant resolvedAt
) {
    public static IncidentResponse fromEntity(Incident incident) {
        return new IncidentResponse(
                incident.getId(),
                incident.getTitle(),
                incident.getDescription(),
                incident.getServiceName(),
                incident.getErrorMessage(),
                incident.getSeverity(),
                incident.getStatus(),
                incident.getOwner(),
                incident.getResolutionNotes(),
                incident.getCreatedAt(),
                incident.getUpdatedAt(),
                incident.getResolvedAt()
        );
    }
}
