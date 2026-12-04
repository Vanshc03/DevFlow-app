package com.devflow.kafka.event;

public enum IncidentEventType {
    INCIDENT_CREATED,
    STATUS_CHANGED,
    SEVERITY_CHANGED,
    OWNER_ASSIGNED,
    INCIDENT_RESOLVED,
    INCIDENT_CLOSED
}
