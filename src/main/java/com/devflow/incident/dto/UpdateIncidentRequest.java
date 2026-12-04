package com.devflow.incident.dto;

import com.devflow.incident.model.IncidentSeverity;
import com.devflow.incident.model.IncidentStatus;
import jakarta.validation.constraints.Size;

public record UpdateIncidentRequest(
        @Size(max = 255, message = "Title must not exceed 255 characters")
        String title,

        String description,

        @Size(max = 100, message = "Service name must not exceed 100 characters")
        String serviceName,

        String errorMessage,

        IncidentSeverity severity,

        IncidentStatus status,

        @Size(max = 100, message = "Owner name must not exceed 100 characters")
        String owner,

        String resolutionNotes,

        String changedBy,

        String changeComment
) {
}
