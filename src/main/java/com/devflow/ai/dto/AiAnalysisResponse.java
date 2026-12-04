package com.devflow.ai.dto;

import com.devflow.incident.model.IncidentSeverity;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AiAnalysisResponse(
        UUID incidentId,
        Instant analyzedAt,
        String category,
        double confidenceScore,
        String rootCauseHypothesis,
        List<String> immediateMitigations,
        List<String> permanentRemediations,
        List<String> runbookCommands,
        IncidentSeverity recommendedSeverity,
        List<SimilarIncidentResponse> similarIncidents,
        String aiEngine
) {}
