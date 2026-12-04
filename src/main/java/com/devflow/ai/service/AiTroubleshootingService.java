package com.devflow.ai.service;

import com.devflow.ai.dto.AiAnalysisResponse;
import com.devflow.ai.dto.ApplyResolutionRequest;
import com.devflow.ai.dto.IncidentSummaryResponse;
import com.devflow.ai.dto.SimilarIncidentResponse;
import com.devflow.incident.dto.IncidentResponse;

import java.util.List;
import java.util.UUID;

public interface AiTroubleshootingService {
    AiAnalysisResponse analyzeIncident(UUID id);
    List<SimilarIncidentResponse> findSimilarIncidents(UUID id, int limit);
    IncidentSummaryResponse generateIncidentSummary(UUID id);
    IncidentResponse applyResolution(UUID id, ApplyResolutionRequest request);
}
