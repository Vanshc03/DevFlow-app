package com.devflow.ai.service;

import com.devflow.ai.dto.IncidentSummaryResponse;
import com.devflow.incident.model.Incident;
import com.devflow.incident.model.IncidentHistory;
import com.devflow.incident.model.IncidentStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Component
@Slf4j
public class IncidentSummarizerService {

    public IncidentSummaryResponse generateSummary(Incident incident) {
        log.info("Generating incident post-mortem and executive summary for incident ID: {}", incident.getId());

        String durationStr = calculateDuration(incident);
        List<String> highlights = extractTimelineHighlights(incident);
        String executiveSummary = buildExecutiveSummary(incident, durationStr);
        String markdownReport = buildMarkdownReport(incident, durationStr, highlights, executiveSummary);

        return new IncidentSummaryResponse(
                incident.getId(),
                incident.getTitle(),
                incident.getStatus(),
                incident.getSeverity(),
                executiveSummary,
                durationStr,
                incident.getCreatedAt(),
                incident.getResolvedAt(),
                highlights,
                markdownReport
        );
    }

    private String calculateDuration(Incident incident) {
        Instant start = incident.getCreatedAt() != null ? incident.getCreatedAt() : Instant.now();
        Instant end = incident.getResolvedAt() != null ? incident.getResolvedAt() : Instant.now();

        Duration duration = Duration.between(start, end);
        long hours = duration.toHours();
        long minutes = duration.toMinutesPart();
        long seconds = duration.toSecondsPart();

        if (hours > 0) {
            return String.format("%dh %dm", hours, minutes);
        } else if (minutes > 0) {
            return String.format("%dm %ds", minutes, seconds);
        } else {
            return String.format("%ds", Math.max(1, seconds));
        }
    }

    private List<String> extractTimelineHighlights(Incident incident) {
        List<String> highlights = new ArrayList<>();
        if (incident.getHistory() != null) {
            for (IncidentHistory h : incident.getHistory()) {
                String actor = h.getChangedBy() != null ? h.getChangedBy() : "System";
                String action = h.getAction() != null ? h.getAction() : "UPDATED";
                String comment = h.getComment() != null ? " (" + h.getComment() + ")" : "";
                highlights.add(String.format("[%s] %s by %s%s",
                        h.getTimestamp() != null ? h.getTimestamp().toString().substring(11, 19) + " UTC" : "N/A",
                        action,
                        actor,
                        comment));
            }
        }
        if (highlights.isEmpty()) {
            highlights.add("Incident initialized with status " + incident.getStatus());
        }
        return highlights;
    }

    private String buildExecutiveSummary(Incident incident, String durationStr) {
        String service = incident.getServiceName() != null ? incident.getServiceName() : "core platform";
        boolean isResolved = incident.getStatus() == IncidentStatus.RESOLVED || incident.getStatus() == IncidentStatus.CLOSED;

        if (isResolved) {
            String notes = incident.getResolutionNotes() != null && !incident.getResolutionNotes().isBlank()
                    ? incident.getResolutionNotes()
                    : "Issue resolved and validated by engineering.";
            return String.format(
                    "Incident '%s' impacting service '%s' with severity %s was successfully resolved in %s. Resolution summary: %s",
                    incident.getTitle(), service, incident.getSeverity(), durationStr, notes
            );
        } else {
            return String.format(
                    "Ongoing %s incident '%s' impacting service '%s'. Currently in status '%s' owned by '%s' (active duration: %s).",
                    incident.getSeverity(), incident.getTitle(), service, incident.getStatus(),
                    incident.getOwner() != null ? incident.getOwner() : "Unassigned", durationStr
            );
        }
    }

    private String buildMarkdownReport(
            Incident incident,
            String durationStr,
            List<String> highlights,
            String executiveSummary
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("# Incident Post-Mortem Report: ").append(incident.getTitle()).append("\n\n");
        sb.append("| Metric | Value |\n");
        sb.append("|---|---|\n");
        sb.append("| **Incident ID** | `").append(incident.getId()).append("` |\n");
        sb.append("| **Affected Service** | `").append(incident.getServiceName() != null ? incident.getServiceName() : "N/A").append("` |\n");
        sb.append("| **Severity** | **").append(incident.getSeverity()).append("** |\n");
        sb.append("| **Final Status** | `").append(incident.getStatus()).append("` |\n");
        sb.append("| **Primary Owner** | `").append(incident.getOwner() != null ? incident.getOwner() : "Unassigned").append("` |\n");
        sb.append("| **Mean Time to Resolution (MTTR)** | ").append(durationStr).append(" |\n");
        sb.append("| **Created At** | ").append(incident.getCreatedAt()).append(" |\n");
        sb.append("| **Resolved At** | ").append(incident.getResolvedAt() != null ? incident.getResolvedAt() : "Ongoing").append(" |\n\n");

        sb.append("## Executive Summary\n\n");
        sb.append(executiveSummary).append("\n\n");

        sb.append("## Description & Symptoms\n\n");
        sb.append(incident.getDescription()).append("\n\n");

        if (incident.getErrorMessage() != null && !incident.getErrorMessage().isBlank()) {
            sb.append("## Error Logs / Diagnostic Trace\n\n```\n");
            sb.append(incident.getErrorMessage()).append("\n```\n\n");
        }

        if (incident.getResolutionNotes() != null && !incident.getResolutionNotes().isBlank()) {
            sb.append("## Root Cause & Corrective Action Taken\n\n");
            sb.append(incident.getResolutionNotes()).append("\n\n");
        }

        sb.append("## Chronological Event Timeline\n\n");
        for (String highlight : highlights) {
            sb.append("- ").append(highlight).append("\n");
        }
        sb.append("\n---\n*Report generated automatically by DevFlow AI Engine.*\n");

        return sb.toString();
    }
}
