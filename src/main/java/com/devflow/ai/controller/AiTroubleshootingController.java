package com.devflow.ai.controller;

import com.devflow.ai.dto.AiAnalysisResponse;
import com.devflow.ai.dto.ApplyResolutionRequest;
import com.devflow.ai.dto.IncidentSummaryResponse;
import com.devflow.ai.dto.SimilarIncidentResponse;
import com.devflow.ai.service.AiTroubleshootingService;
import com.devflow.incident.dto.IncidentResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/incidents/{id}/ai")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AiTroubleshootingController {

    private final AiTroubleshootingService aiTroubleshootingService;

    @PostMapping("/analyze")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER')")
    public ResponseEntity<AiAnalysisResponse> analyzeIncident(@PathVariable UUID id) {
        return ResponseEntity.ok(aiTroubleshootingService.analyzeIncident(id));
    }

    @GetMapping("/similar")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER', 'VIEWER')")
    public ResponseEntity<List<SimilarIncidentResponse>> getSimilarIncidents(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "3") int limit) {
        return ResponseEntity.ok(aiTroubleshootingService.findSimilarIncidents(id, limit));
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER', 'VIEWER')")
    public ResponseEntity<IncidentSummaryResponse> getIncidentSummary(@PathVariable UUID id) {
        return ResponseEntity.ok(aiTroubleshootingService.generateIncidentSummary(id));
    }

    @PostMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER', 'VIEWER')")
    public ResponseEntity<IncidentSummaryResponse> generateIncidentSummaryPost(@PathVariable UUID id) {
        return ResponseEntity.ok(aiTroubleshootingService.generateIncidentSummary(id));
    }

    @PostMapping("/apply-resolution")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER')")
    public ResponseEntity<IncidentResponse> applyResolution(
            @PathVariable UUID id,
            @Valid @RequestBody ApplyResolutionRequest request) {
        return ResponseEntity.ok(aiTroubleshootingService.applyResolution(id, request));
    }
}
