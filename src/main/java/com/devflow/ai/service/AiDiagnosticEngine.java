package com.devflow.ai.service;

import com.devflow.ai.dto.AiAnalysisResponse;
import com.devflow.ai.dto.SimilarIncidentResponse;
import com.devflow.incident.model.Incident;
import com.devflow.incident.model.IncidentSeverity;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@Slf4j
public class AiDiagnosticEngine {

    private static final Pattern STACK_FRAME_PATTERN =
            Pattern.compile("at\\s+([a-zA-Z0-9_.$]+)\\.([a-zA-Z0-9_$]+)\\(([^:]+):(\\d+)\\)");

    public AiAnalysisResponse diagnose(Incident incident, List<SimilarIncidentResponse> similarIncidents) {
        log.info("Running AI diagnostic analysis on incident ID: {} ('{}')", incident.getId(), incident.getTitle());

        String combinedText = buildAnalysisContext(incident);
        String category = detectCategory(combinedText);

        double confidenceScore = calculateConfidence(incident, similarIncidents, category);
        IncidentSeverity recommendedSeverity = determineRecommendedSeverity(category, incident.getSeverity());

        List<String> immediateMitigations = new ArrayList<>();
        List<String> permanentRemediations = new ArrayList<>();
        List<String> runbookCommands = new ArrayList<>();
        String rootCause = buildRootCauseHypothesis(incident, category, combinedText, immediateMitigations, permanentRemediations, runbookCommands);

        // Enrich with Historical RAG Insights if available
        if (!similarIncidents.isEmpty()) {
            SimilarIncidentResponse topMatch = similarIncidents.get(0);
            if (topMatch.resolutionNotes() != null && !topMatch.resolutionNotes().isBlank()) {
                immediateMitigations.add(0, "Historical Proven Fix (from incident #" + topMatch.id().toString().substring(0, 8) + "): " + topMatch.resolutionNotes());
            }
        }

        return new AiAnalysisResponse(
                incident.getId(),
                Instant.now(),
                category,
                confidenceScore,
                rootCause,
                immediateMitigations,
                permanentRemediations,
                runbookCommands,
                recommendedSeverity,
                similarIncidents,
                "DevFlow-RAG-DiagnosticEngine-v2"
        );
    }

    private String buildAnalysisContext(Incident incident) {
        StringBuilder sb = new StringBuilder();
        if (incident.getTitle() != null) sb.append(incident.getTitle()).append(" ");
        if (incident.getDescription() != null) sb.append(incident.getDescription()).append(" ");
        if (incident.getErrorMessage() != null) sb.append(incident.getErrorMessage()).append(" ");
        if (incident.getServiceName() != null) sb.append(incident.getServiceName()).append(" ");
        return sb.toString().toLowerCase();
    }

    private String detectCategory(String text) {
        if (text.contains("hikaripool") || text.contains("connection is not available") ||
                text.contains("psqlexception") || text.contains("deadlock") || text.contains("connection pool") ||
                text.contains("too many connections") || text.contains("lock timeout") || text.contains("database")) {
            return "DATABASE_CONNECTION_POOL_EXHAUSTION";
        }
        if (text.contains("kafka") || text.contains("commitfailedexception") ||
                text.contains("recordtoolargeexception") || text.contains("broker") ||
                text.contains("consumer lag") || text.contains("rebalance")) {
            return "KAFKA_BROKER_TIMEOUT_OR_LAG";
        }
        if (text.contains("redis") || text.contains("jedis") || text.contains("lettuce") ||
                text.contains("maxmemory") || text.contains("cache cluster") || text.contains("cluster partition")) {
            return "REDIS_CACHE_PARTITION_OR_OOM";
        }
        if (text.contains("outofmemoryerror") || text.contains("heap space") ||
                text.contains("metaspace") || text.contains("gc overhead")) {
            return "MEMORY_LEAK_OR_OOM";
        }
        if (text.contains("sockettimeoutexception") || text.contains("connectexception") ||
                text.contains("504 gateway") || text.contains("502 bad gateway") ||
                text.contains("circuit breaker") || text.contains("connection refused")) {
            return "MICROSERVICE_NETWORK_OR_TIMEOUT";
        }
        if (text.contains("jwt") || text.contains("token expired") || text.contains("signatureexception") ||
                text.contains("access denied") || text.contains("401 unauthorized") || text.contains("403 forbidden")) {
            return "SECURITY_AUTHENTICATION_FAILURE";
        }
        return "GENERIC_APPLICATION_EXCEPTION";
    }

    private String buildRootCauseHypothesis(
            Incident incident,
            String category,
            String combinedText,
            List<String> immediate,
            List<String> permanent,
            List<String> runbook
    ) {
        String service = incident.getServiceName() != null ? incident.getServiceName() : "target-service";

        switch (category) {
            case "DATABASE_CONNECTION_POOL_EXHAUSTION" -> {
                immediate.add("Temporarily increase connection pool size in 'spring.datasource.hikari.maximum-pool-size'.");
                immediate.add("Terminate zombie transactions holding locks in PostgreSQL using pg_terminate_backend.");
                immediate.add("Restart idle backend worker replicas to release unreturned pooled connections.");

                permanent.add("Audit slow unindexed queries and add database indexes for frequently filtered columns.");
                permanent.add("Enforce strict query timeout limits via 'spring.jpa.properties.hibernate.jdbc.time_zone' / default_query_timeout.");
                permanent.add("Review @Transactional boundaries to ensure remote HTTP or Kafka calls are not executed inside open DB transactions.");

                runbook.add("docker exec -it devflow-postgres psql -U postgres -d devflow -c \"SELECT pid, state, now() - query_start AS duration, query FROM pg_stat_activity WHERE state != 'idle' ORDER BY duration DESC LIMIT 5;\"");
                runbook.add("docker exec -it devflow-postgres psql -U postgres -d devflow -c \"SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE state = 'idle in transaction' AND now() - state_change > interval '2 minutes';\"");

                return String.format(
                        "HikariCP connection pool exhaustion detected in service '%s'. Active worker threads are stalled waiting for free database connections. This is typically caused by unindexed table scans or long-running transactions exceeding the maximum pool capacity.",
                        service
                );
            }

            case "KAFKA_BROKER_TIMEOUT_OR_LAG" -> {
                immediate.add("Check consumer lag across partitions for topic 'devflow.incident.events'.");
                immediate.add("Restart stalled consumer pods to trigger a clean consumer group partition rebalance.");
                immediate.add("Inspect Dead-Letter Queue (DLQ) for poisoned messages causing infinite retries.");

                permanent.add("Adjust 'max.poll.interval.ms' and reduce 'max.poll.records' to prevent consumer heartbeats from timing out during heavy batch execution.");
                permanent.add("Enable Kafka idempotent producers with transactional delivery semantics.");

                runbook.add("docker exec -it devflow-kafka kafka-consumer-groups --bootstrap-server localhost:9092 --describe --group devflow-incident-group");
                runbook.add("docker exec -it devflow-kafka kafka-topics --bootstrap-server localhost:9092 --describe --topic devflow.incident.events");

                return String.format(
                        "Kafka event consumer lag or broker disconnection detected in service '%s'. Consumer group failed to process batches within expected poll interval, triggering partition rebalances or message routing delays.",
                        service
                );
            }

            case "REDIS_CACHE_PARTITION_OR_OOM" -> {
                immediate.add("Confirm CustomCacheErrorHandler is gracefully falling back to database reads without failing requests.");
                immediate.add("Purge transient cache keys via DevFlow Cache Modal or POST /api/v1/cache/clear?cacheName=incident-stats.");
                immediate.add("Check Redis cluster connectivity and node heartbeat status.");

                permanent.add("Set Redis 'maxmemory-policy' to 'allkeys-lru' to automatically evict stale entries under high memory pressure.");
                permanent.add("Tune Lettuce connection pooling parameters and socket timeout configurations.");

                runbook.add("docker exec -it devflow-redis redis-cli info memory");
                runbook.add("docker exec -it devflow-redis redis-cli info clients");
                runbook.add("docker exec -it devflow-redis redis-cli ping");

                return String.format(
                        "Redis in-memory caching tier timeout or network partition detected for service '%s'. Cache lookups are encountering network latency or memory eviction limits.",
                        service
                );
            }

            case "MEMORY_LEAK_OR_OOM" -> {
                immediate.add("Capture an immediate heap dump (.hprof) from the running container before termination.");
                immediate.add("Perform a rolling restart of the saturated service container instance.");

                permanent.add("Inspect heap dump with Eclipse Memory Analyzer (MAT) to identify retained object graphs.");
                permanent.add("Adjust container JVM limits: '-Xms1g -Xmx2g -XX:+UseG1GC -XX:+HeapDumpOnOutOfMemoryError'.");

                runbook.add("jcmd 1 GC.heap_dump /tmp/oom_dump.hprof");
                runbook.add("jstat -gcutil 1 1000 5");

                return String.format(
                        "JVM heap memory exhaustion (OutOfMemoryError) detected in service '%s'. Memory allocation rate exceeded garbage collector reclamation capacity.",
                        service
                );
            }

            case "MICROSERVICE_NETWORK_OR_TIMEOUT" -> {
                immediate.add("Verify health of upstream dependency via HTTP GET /actuator/health.");
                immediate.add("Activate circuit breaker fallback to return degraded responses instead of cascading timeouts.");

                permanent.add("Configure Resilience4j circuit breakers with exponential backoff and jitter.");
                permanent.add("Adjust HTTP connection pool read and connect timeouts.");

                runbook.add("curl -iv http://localhost:8080/actuator/health");
                runbook.add("netstat -an | grep ESTABLISHED | wc -l");

                return String.format(
                        "Inter-service communication failure or network timeout detected between service '%s' and downstream dependencies.",
                        service
                );
            }

            case "SECURITY_AUTHENTICATION_FAILURE" -> {
                immediate.add("Verify system clock synchronization (NTP) across servers to prevent clock drift.");
                immediate.add("Check client Bearer token format and expiry claims.");

                permanent.add("Implement automatic refresh token rotation and client-side retry on 401.");
                permanent.add("Review method security expressions in SecurityConfig.java.");

                runbook.add("curl -s -X POST http://localhost:8080/api/v1/auth/login -H \"Content-Type: application/json\" -d '{\"usernameOrEmail\":\"engineer\",\"password\":\"engineer123\"}'");

                return String.format(
                        "Security authentication or authorization failure in service '%s'. JWT signature validation or role permission checks failed.",
                        service
                );
            }

            default -> {
                // Parse stack frame if present
                String stackDetail = extractTopStackFrame(incident.getErrorMessage());
                immediate.add("Inspect latest application log streams for unhandled exceptions.");
                immediate.add("Verify input payload validation constraints and service configuration parameters.");

                permanent.add("Add defensive null checks, validation constraints, and comprehensive unit tests.");
                permanent.add("Centralize error handling with customized GlobalExceptionHandler logic.");

                runbook.add("tail -n 100 /var/log/application.log");

                return String.format(
                        "Application exception encountered in service '%s'%s. Check the diagnostic logs and error stack trace for details.",
                        service,
                        stackDetail.isBlank() ? "" : " at " + stackDetail
                );
            }
        }
    }

    private String extractTopStackFrame(String errorMessage) {
        if (errorMessage == null) return "";
        Matcher matcher = STACK_FRAME_PATTERN.matcher(errorMessage);
        if (matcher.find()) {
            return String.format("%s.%s (%s:%s)",
                    matcher.group(1), matcher.group(2), matcher.group(3), matcher.group(4));
        }
        return "";
    }

    private double calculateConfidence(Incident incident, List<SimilarIncidentResponse> similar, String category) {
        double score = 0.70;

        if (!"GENERIC_APPLICATION_EXCEPTION".equals(category)) {
            score += 0.15;
        }
        if (incident.getErrorMessage() != null && incident.getErrorMessage().length() > 50) {
            score += 0.08;
        }
        if (!similar.isEmpty() && similar.get(0).similarityScore() > 0.5) {
            score += 0.05;
        }

        return Math.min(0.98, Math.round(score * 100.0) / 100.0);
    }

    private IncidentSeverity determineRecommendedSeverity(String category, IncidentSeverity current) {
        if ("DATABASE_CONNECTION_POOL_EXHAUSTION".equals(category) || "MEMORY_LEAK_OR_OOM".equals(category)) {
            return IncidentSeverity.CRITICAL;
        }
        if ("KAFKA_BROKER_TIMEOUT_OR_LAG".equals(category) || "REDIS_CACHE_PARTITION_OR_OOM".equals(category) ||
                "MICROSERVICE_NETWORK_OR_TIMEOUT".equals(category)) {
            return IncidentSeverity.HIGH;
        }
        return current != null ? current : IncidentSeverity.MEDIUM;
    }
}
