package com.devflow.incident.dto;

import com.devflow.incident.model.IncidentSeverity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateIncidentRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 255, message = "Title must not exceed 255 characters")
        String title,

        @NotBlank(message = "Description is required")
        String description,

        @Size(max = 100, message = "Service name must not exceed 100 characters")
        String serviceName,

        String errorMessage,

        @NotNull(message = "Severity is required")
        IncidentSeverity severity,

        @Size(max = 100, message = "Owner name must not exceed 100 characters")
        String owner,

        String createdBy
) {
}
