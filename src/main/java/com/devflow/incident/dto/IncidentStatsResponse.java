package com.devflow.incident.dto;

public record IncidentStatsResponse(
        long totalCount,
        long openCount,
        long investigatingCount,
        long criticalCount,
        long highCount,
        long resolvedCount,
        long closedCount
) {
}
