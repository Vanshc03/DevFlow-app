package com.devflow.incident.service;

import com.devflow.incident.dto.CreateIncidentRequest;
import com.devflow.incident.dto.IncidentHistoryResponse;
import com.devflow.incident.dto.IncidentResponse;
import com.devflow.incident.dto.IncidentStatsResponse;
import com.devflow.incident.dto.UpdateIncidentRequest;
import com.devflow.incident.model.IncidentSeverity;
import com.devflow.incident.model.IncidentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface IncidentService {

    IncidentResponse createIncident(CreateIncidentRequest request);

    IncidentStatsResponse getIncidentStats();

    IncidentResponse getIncidentById(UUID id);

    Page<IncidentResponse> getIncidents(
            IncidentStatus status,
            IncidentSeverity severity,
            String owner,
            String serviceName,
            String search,
            Pageable pageable
    );

    IncidentResponse updateIncident(UUID id, UpdateIncidentRequest request);

    void deleteIncident(UUID id);

    List<IncidentHistoryResponse> getIncidentHistory(UUID id);
}
