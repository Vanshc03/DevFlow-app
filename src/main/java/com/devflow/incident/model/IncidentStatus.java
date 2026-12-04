package com.devflow.incident.model;

import java.util.Set;

public enum IncidentStatus {
    OPEN,
    INVESTIGATING,
    RESOLVED,
    CLOSED;

    public boolean canTransitionTo(IncidentStatus next) {
        if (this == next) {
            return true;
        }

        return switch (this) {
            case OPEN -> Set.of(INVESTIGATING, RESOLVED, CLOSED).contains(next);
            case INVESTIGATING -> Set.of(OPEN, RESOLVED, CLOSED).contains(next);
            case RESOLVED -> Set.of(INVESTIGATING, CLOSED, OPEN).contains(next);
            case CLOSED -> Set.of(OPEN).contains(next); // reopening a closed incident
        };
    }
}
