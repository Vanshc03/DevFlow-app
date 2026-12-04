package com.devflow.ai.service;

import com.devflow.ai.dto.AiAnalysisResponse;
import com.devflow.ai.dto.ApplyResolutionRequest;
import com.devflow.ai.dto.IncidentSummaryResponse;
import com.devflow.ai.dto.SimilarIncidentResponse;
import com.devflow.incident.dto.IncidentResponse;
import com.devflow.incident.exception.InvalidStateTransitionException;
import com.devflow.incident.exception.ResourceNotFoundException;
import com.devflow.incident.model.Incident;
import com.devflow.incident.model.IncidentHistory;
import com.devflow.incident.model.IncidentStatus;
import com.devflow.incident.repository.IncidentRepository;
import com.devflow.kafka.event.IncidentEvent;
import com.devflow.kafka.event.IncidentEventType;
import com.devflow.kafka.producer.IncidentEventProducer;
import com.devflow.security.util.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class AiTroubleshootingServiceImpl implements AiTroubleshootingService {

    private final IncidentRepository incidentRepository;
    private final SimilarIncidentMatcher similarIncidentMatcher;
    private final AiDiagnosticEngine aiDiagnosticEngine;
    private final IncidentSummarizerService incidentSummarizerService;
    private final IncidentEventProducer incidentEventProducer;

    @Override
    public AiAnalysisResponse analyzeIncident(UUID id) {
        log.info("Requesting AI analysis for incident ID: {}", id);
        Incident incident = findIncidentOrThrow(id);
        List<SimilarIncidentResponse> similarIncidents = similarIncidentMatcher.findSimilarIncidents(incident, 3);
        return aiDiagnosticEngine.diagnose(incident, similarIncidents);
    }

    @Override
    public List<SimilarIncidentResponse> findSimilarIncidents(UUID id, int limit) {
        log.info("Requesting similar historical incidents for incident ID: {}", id);
        Incident incident = findIncidentOrThrow(id);
        return similarIncidentMatcher.findSimilarIncidents(incident, limit > 0 ? limit : 3);
    }

    @Override
    public IncidentSummaryResponse generateIncidentSummary(UUID id) {
        log.info("Requesting incident summary and post-mortem for incident ID: {}", id);
        Incident incident = findIncidentOrThrow(id);
        return incidentSummarizerService.generateSummary(incident);
    }

    @Override
    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "incidents", key = "#id"),
            @CacheEvict(value = "incident-stats", allEntries = true),
            @CacheEvict(value = "incident-history", key = "#id")
    })
    public IncidentResponse applyResolution(UUID id, ApplyResolutionRequest request) {
        log.info("Applying AI-recommended resolution to incident ID: {}", id);
        Incident incident = findIncidentOrThrow(id);

        String actor = SecurityUtils.getCurrentUsername().orElse("system");
        incident.setResolutionNotes(request.resolutionNotes().trim());

        IncidentStatus originalStatus = incident.getStatus();
        boolean statusChanged = false;

        if (request.markResolved() && originalStatus != IncidentStatus.RESOLVED && originalStatus != IncidentStatus.CLOSED) {
            if (!originalStatus.canTransitionTo(IncidentStatus.RESOLVED)) {
                throw new InvalidStateTransitionException(
                        String.format("Cannot transition incident status from %s to %s", originalStatus, IncidentStatus.RESOLVED)
                );
            }
            incident.setStatus(IncidentStatus.RESOLVED);
            incident.setResolvedAt(Instant.now());
            statusChanged = true;

            incident.addHistory(IncidentHistory.builder()
                    .action("STATUS_CHANGED")
                    .oldValue(originalStatus.name())
                    .newValue(IncidentStatus.RESOLVED.name())
                    .changedBy(actor)
                    .comment(request.comment() != null && !request.comment().isBlank()
                            ? request.comment().trim()
                            : "Resolved via DevFlow AI Troubleshooter recommendation")
                    .build());
        }

        incident.addHistory(IncidentHistory.builder()
                .action("RESOLUTION_NOTES_UPDATED")
                .oldValue(null)
                .newValue("Updated resolution notes")
                .changedBy(actor)
                .comment("Applied AI troubleshooting recommendations")
                .build());

        Incident saved = incidentRepository.save(incident);

        if (statusChanged) {
            incidentEventProducer.publishEvent(IncidentEvent.builder()
                    .incidentId(saved.getId())
                    .eventType(IncidentEventType.INCIDENT_RESOLVED)
                    .severity(saved.getSeverity())
                    .status(saved.getStatus())
                    .previousStatus(originalStatus)
                    .serviceName(saved.getServiceName())
                    .title(saved.getTitle())
                    .owner(saved.getOwner())
                    .actor(actor)
                    .comment(request.comment() != null ? request.comment() : "Resolved via DevFlow AI Troubleshooter recommendation")
                    .build());
        }

        return IncidentResponse.fromEntity(saved);
    }

    private Incident findIncidentOrThrow(UUID id) {
        return incidentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found with id: " + id));
    }
}
