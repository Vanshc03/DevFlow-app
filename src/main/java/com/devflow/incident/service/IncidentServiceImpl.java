package com.devflow.incident.service;

import com.devflow.incident.dto.CreateIncidentRequest;
import com.devflow.incident.dto.IncidentHistoryResponse;
import com.devflow.incident.dto.IncidentResponse;
import com.devflow.incident.dto.IncidentStatsResponse;
import com.devflow.incident.dto.UpdateIncidentRequest;
import com.devflow.incident.exception.InvalidStateTransitionException;
import com.devflow.incident.exception.ResourceNotFoundException;
import com.devflow.incident.model.Incident;
import com.devflow.incident.model.IncidentHistory;
import com.devflow.incident.model.IncidentSeverity;
import com.devflow.incident.model.IncidentStatus;
import com.devflow.incident.repository.IncidentHistoryRepository;
import com.devflow.incident.repository.IncidentRepository;
import com.devflow.kafka.event.IncidentEvent;
import com.devflow.kafka.event.IncidentEventType;
import com.devflow.kafka.producer.IncidentEventProducer;
import com.devflow.security.util.SecurityUtils;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class IncidentServiceImpl implements IncidentService {

    private final IncidentRepository incidentRepository;
    private final IncidentHistoryRepository historyRepository;
    private final IncidentEventProducer incidentEventProducer;

    @Override
    @Transactional
    @CacheEvict(value = "incident-stats", allEntries = true)
    public IncidentResponse createIncident(CreateIncidentRequest request) {
        log.info("Creating new incident with title: {}", request.title());

        Incident incident = Incident.builder()
                .title(request.title().trim())
                .description(request.description().trim())
                .serviceName(request.serviceName() != null ? request.serviceName().trim() : null)
                .errorMessage(request.errorMessage() != null ? request.errorMessage().trim() : null)
                .severity(request.severity() != null ? request.severity() : IncidentSeverity.MEDIUM)
                .status(IncidentStatus.OPEN)
                .owner(request.owner() != null ? request.owner().trim() : null)
                .build();

        String author = (request.createdBy() != null && !request.createdBy().isBlank())
                ? request.createdBy().trim()
                : SecurityUtils.getCurrentUsername().orElse("system");

        IncidentHistory creationHistory = IncidentHistory.builder()
                .action("CREATED")
                .newValue(incident.getStatus().name())
                .changedBy(author)
                .comment("Incident created")
                .build();

        incident.addHistory(creationHistory);

        Incident saved = incidentRepository.save(incident);
        log.info("Created incident with id: {}", saved.getId());

        incidentEventProducer.publishEvent(IncidentEvent.builder()
                .incidentId(saved.getId())
                .eventType(IncidentEventType.INCIDENT_CREATED)
                .title(saved.getTitle())
                .serviceName(saved.getServiceName())
                .severity(saved.getSeverity())
                .status(saved.getStatus())
                .owner(saved.getOwner())
                .actor(author)
                .comment("Incident created")
                .build());

        return IncidentResponse.fromEntity(saved);
    }

    @Override
    @Cacheable(value = "incident-stats", key = "'summary'")
    public IncidentStatsResponse getIncidentStats() {
        log.info("Computing incident statistics from database");
        long total = incidentRepository.count();
        long open = incidentRepository.countByStatus(IncidentStatus.OPEN);
        long investigating = incidentRepository.countByStatus(IncidentStatus.INVESTIGATING);
        long critical = incidentRepository.countBySeverity(IncidentSeverity.CRITICAL);
        long high = incidentRepository.countBySeverity(IncidentSeverity.HIGH);
        long resolved = incidentRepository.countByStatus(IncidentStatus.RESOLVED);
        long closed = incidentRepository.countByStatus(IncidentStatus.CLOSED);

        return new IncidentStatsResponse(total, open, investigating, critical, high, resolved, closed);
    }

    @Override
    @Cacheable(value = "incidents", key = "#id")
    public IncidentResponse getIncidentById(UUID id) {
        log.info("Fetching incident {} from database", id);
        Incident incident = incidentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found with id: " + id));
        return IncidentResponse.fromEntity(incident);
    }

    @Override
    public Page<IncidentResponse> getIncidents(
            IncidentStatus status,
            IncidentSeverity severity,
            String owner,
            String serviceName,
            String search,
            Pageable pageable
    ) {
        Specification<Incident> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (severity != null) {
                predicates.add(cb.equal(root.get("severity"), severity));
            }
            if (owner != null && !owner.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("owner")), owner.trim().toLowerCase()));
            }
            if (serviceName != null && !serviceName.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("serviceName")), serviceName.trim().toLowerCase()));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                Predicate titleMatch = cb.like(cb.lower(root.get("title")), pattern);
                Predicate descMatch = cb.like(cb.lower(root.get("description")), pattern);
                predicates.add(cb.or(titleMatch, descMatch));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return incidentRepository.findAll(spec, pageable).map(IncidentResponse::fromEntity);
    }

    @Override
    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "incidents", key = "#id"),
            @CacheEvict(value = "incident-stats", allEntries = true),
            @CacheEvict(value = "incident-history", key = "#id")
    })
    public IncidentResponse updateIncident(UUID id, UpdateIncidentRequest request) {
        log.info("Updating incident with id: {}", id);
        Incident incident = incidentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found with id: " + id));

        IncidentStatus originalStatus = incident.getStatus();

        String actor = (request.changedBy() != null && !request.changedBy().isBlank())
                ? request.changedBy().trim()
                : SecurityUtils.getCurrentUsername().orElse("system");

        // Status update & transition validation
        if (request.status() != null && request.status() != incident.getStatus()) {
            IncidentStatus oldStatus = incident.getStatus();
            IncidentStatus newStatus = request.status();

            if (!oldStatus.canTransitionTo(newStatus)) {
                throw new InvalidStateTransitionException(
                        String.format("Invalid status transition from %s to %s", oldStatus, newStatus)
                );
            }

            incident.setStatus(newStatus);
            if (newStatus == IncidentStatus.RESOLVED || newStatus == IncidentStatus.CLOSED) {
                incident.setResolvedAt(Instant.now());
            } else if (newStatus == IncidentStatus.OPEN) {
                incident.setResolvedAt(null);
            }

            incident.addHistory(IncidentHistory.builder()
                    .action("STATUS_CHANGED")
                    .oldValue(oldStatus.name())
                    .newValue(newStatus.name())
                    .changedBy(actor)
                    .comment(request.changeComment())
                    .build());
        }

        // Severity update
        if (request.severity() != null && request.severity() != incident.getSeverity()) {
            IncidentSeverity oldSeverity = incident.getSeverity();
            incident.setSeverity(request.severity());

            incident.addHistory(IncidentHistory.builder()
                    .action("SEVERITY_CHANGED")
                    .oldValue(oldSeverity.name())
                    .newValue(request.severity().name())
                    .changedBy(actor)
                    .comment(request.changeComment())
                    .build());
        }

        // Owner update
        if (request.owner() != null && !Objects.equals(request.owner().trim(), incident.getOwner())) {
            String oldOwner = incident.getOwner();
            String newOwner = request.owner().trim().isBlank() ? null : request.owner().trim();
            incident.setOwner(newOwner);

            incident.addHistory(IncidentHistory.builder()
                    .action("OWNER_CHANGED")
                    .oldValue(oldOwner)
                    .newValue(newOwner)
                    .changedBy(actor)
                    .comment(request.changeComment())
                    .build());
        }

        if (request.title() != null && !request.title().isBlank()) {
            incident.setTitle(request.title().trim());
        }
        if (request.description() != null && !request.description().isBlank()) {
            incident.setDescription(request.description().trim());
        }
        if (request.serviceName() != null) {
            incident.setServiceName(request.serviceName().trim().isBlank() ? null : request.serviceName().trim());
        }
        if (request.errorMessage() != null) {
            incident.setErrorMessage(request.errorMessage().trim().isBlank() ? null : request.errorMessage().trim());
        }
        if (request.resolutionNotes() != null) {
            incident.setResolutionNotes(request.resolutionNotes().trim().isBlank() ? null : request.resolutionNotes().trim());
        }

        Incident saved = incidentRepository.save(incident);
        log.info("Successfully updated incident {}", id);

        IncidentEventType eventType = IncidentEventType.STATUS_CHANGED;
        if (saved.getStatus() == IncidentStatus.RESOLVED) {
            eventType = IncidentEventType.INCIDENT_RESOLVED;
        } else if (saved.getStatus() == IncidentStatus.CLOSED) {
            eventType = IncidentEventType.INCIDENT_CLOSED;
        } else if (request.owner() != null && !Objects.equals(request.owner().trim(), originalStatus.name())) {
            eventType = IncidentEventType.OWNER_ASSIGNED;
        } else if (request.severity() != null) {
            eventType = IncidentEventType.SEVERITY_CHANGED;
        }

        incidentEventProducer.publishEvent(IncidentEvent.builder()
                .incidentId(saved.getId())
                .eventType(eventType)
                .title(saved.getTitle())
                .serviceName(saved.getServiceName())
                .severity(saved.getSeverity())
                .status(saved.getStatus())
                .previousStatus(originalStatus)
                .owner(saved.getOwner())
                .actor(actor)
                .comment(request.changeComment())
                .build());

        return IncidentResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "incidents", key = "#id"),
            @CacheEvict(value = "incident-stats", allEntries = true),
            @CacheEvict(value = "incident-history", key = "#id")
    })
    public void deleteIncident(UUID id) {
        log.info("Deleting incident with id: {}", id);
        Incident incident = incidentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found with id: " + id));
        incidentRepository.delete(incident);
    }

    @Override
    @Cacheable(value = "incident-history", key = "#id")
    public List<IncidentHistoryResponse> getIncidentHistory(UUID id) {
        if (!incidentRepository.existsById(id)) {
            throw new ResourceNotFoundException("Incident not found with id: " + id);
        }
        return historyRepository.findByIncidentIdOrderByTimestampDesc(id).stream()
                .map(IncidentHistoryResponse::fromEntity)
                .toList();
    }
}
