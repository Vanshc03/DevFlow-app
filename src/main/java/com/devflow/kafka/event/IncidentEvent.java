package com.devflow.kafka.event;

import com.devflow.incident.model.IncidentSeverity;
import com.devflow.incident.model.IncidentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentEvent implements Serializable {

    @Builder.Default
    private UUID eventId = UUID.randomUUID();

    private UUID incidentId;
    private IncidentEventType eventType;
    private String title;
    private String serviceName;
    private IncidentSeverity severity;
    private IncidentStatus status;
    private IncidentStatus previousStatus;
    private String owner;
    private String actor;
    private String comment;

    @Builder.Default
    private Instant timestamp = Instant.now();

    @Builder.Default
    private String correlationId = UUID.randomUUID().toString();
}
