package com.devflow.ai.dto;

import com.devflow.incident.model.IncidentSeverity;
import com.devflow.incident.model.IncidentStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record IncidentSummaryResponse(
        UUID incidentId,
        String title,
        IncidentStatus status,
        IncidentSeverity severity,
        String executiveSummary,
        String duration,
        Instant detectedAt,
        Instant resolvedAt,
        List<String> timelineHighlights,
        String fullMarkdownReport
) {}
