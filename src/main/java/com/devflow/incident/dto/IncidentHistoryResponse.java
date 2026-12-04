package com.devflow.incident.dto;

import com.devflow.incident.model.IncidentHistory;

import java.time.Instant;
import java.util.UUID;

public record IncidentHistoryResponse(
        UUID id,
        UUID incidentId,
        String action,
        String oldValue,
        String newValue,
        String changedBy,
        String comment,
        Instant timestamp
) {
    public static IncidentHistoryResponse fromEntity(IncidentHistory history) {
        return new IncidentHistoryResponse(
                history.getId(),
                history.getIncident().getId(),
                history.getAction(),
                history.getOldValue(),
                history.getNewValue(),
                history.getChangedBy(),
                history.getComment(),
                history.getTimestamp()
        );
    }
}
