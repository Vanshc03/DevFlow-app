package com.devflow.incident.repository;

import com.devflow.incident.model.Incident;
import com.devflow.incident.model.IncidentSeverity;
import com.devflow.incident.model.IncidentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface IncidentRepository extends JpaRepository<Incident, UUID>, JpaSpecificationExecutor<Incident> {
    long countByStatus(IncidentStatus status);
    long countBySeverity(IncidentSeverity severity);
}
