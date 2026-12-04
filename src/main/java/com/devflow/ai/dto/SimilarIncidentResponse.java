package com.devflow.ai.dto;

import com.devflow.incident.model.IncidentSeverity;
import com.devflow.incident.model.IncidentStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SimilarIncidentResponse(
        UUID id,
        String title,
        String serviceName,
        IncidentSeverity severity,
        IncidentStatus status,
        String resolutionNotes,
        Instant resolvedAt,
        double similarityScore,
        List<String> matchingFactors
) {}
