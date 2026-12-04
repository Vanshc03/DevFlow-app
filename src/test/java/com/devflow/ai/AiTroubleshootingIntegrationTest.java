package com.devflow.ai;

import com.devflow.ai.dto.ApplyResolutionRequest;
import com.devflow.incident.dto.CreateIncidentRequest;
import com.devflow.incident.dto.IncidentResponse;
import com.devflow.incident.dto.UpdateIncidentRequest;
import com.devflow.incident.model.IncidentSeverity;
import com.devflow.incident.model.IncidentStatus;
import com.devflow.incident.repository.IncidentRepository;
import com.devflow.incident.service.IncidentService;
import com.devflow.kafka.producer.IncidentEventProducer;
import com.devflow.security.jwt.JwtService;
import com.devflow.security.model.Role;
import com.devflow.security.model.User;
import com.devflow.security.repository.UserRepository;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AiTroubleshootingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IncidentService incidentService;

    @Autowired
    private IncidentRepository incidentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private IncidentEventProducer incidentEventProducer;

    private String adminToken;
    private String engineerToken;
    private String viewerToken;

    @BeforeEach
    void setUp() {
        incidentRepository.deleteAll();

        User admin = userRepository.findByUsername("admin")
                .orElseGet(() -> userRepository.save(User.builder()
                        .username("admin")
                        .email("admin@devflow.io")
                        .password("encoded")
                        .fullName("Admin User")
                        .role(Role.ADMIN)
                        .build()));

        User engineer = userRepository.findByUsername("engineer")
                .orElseGet(() -> userRepository.save(User.builder()
                        .username("engineer")
                        .email("engineer@devflow.io")
                        .password("encoded")
                        .fullName("DevFlow Engineer")
                        .role(Role.ENGINEER)
                        .build()));

        User viewer = userRepository.findByUsername("viewer")
                .orElseGet(() -> userRepository.save(User.builder()
                        .username("viewer")
                        .email("viewer@devflow.io")
                        .password("encoded")
                        .fullName("DevFlow Viewer")
                        .role(Role.VIEWER)
                        .build()));

        adminToken = jwtService.generateToken(admin);
        engineerToken = jwtService.generateToken(engineer);
        viewerToken = jwtService.generateToken(viewer);
    }

    @Test
    void analyzeDatabaseIncident_ShouldDetectPoolExhaustionAndProvideMitigations() throws Exception {
        IncidentResponse created = incidentService.createIncident(new CreateIncidentRequest(
                "Orders DB Connection Pool Starvation",
                "Backend API latency spiked to 25 seconds across checkout endpoints due to connection waiting",
                "orders-service",
                "org.postgresql.util.PSQLException: HikariPool-1 - Connection is not available, request timed out after 30000ms.",
                IncidentSeverity.HIGH,
                "engineer",
                "engineer"
        ));

        mockMvc.perform(post("/api/v1/incidents/" + created.id() + "/ai/analyze")
                        .header("Authorization", "Bearer " + engineerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incidentId").value(created.id().toString()))
                .andExpect(jsonPath("$.category").value("DATABASE_CONNECTION_POOL_EXHAUSTION"))
                .andExpect(jsonPath("$.confidenceScore", greaterThanOrEqualTo(0.80)))
                .andExpect(jsonPath("$.recommendedSeverity").value("CRITICAL"))
                .andExpect(jsonPath("$.rootCauseHypothesis", containsString("HikariCP connection pool exhaustion")))
                .andExpect(jsonPath("$.immediateMitigations", hasSize(greaterThanOrEqualTo(2))))
                .andExpect(jsonPath("$.runbookCommands", hasItem(containsString("pg_stat_activity"))));
    }

    @Test
    void analyzeRedisIncident_ShouldDetectPartitionAndRecommendCacheFlush() throws Exception {
        IncidentResponse created = incidentService.createIncident(new CreateIncidentRequest(
                "Redis Cache Node Cluster Partition",
                "Unable to retrieve cached sessions and metrics from redis cluster node 2",
                "cache-service",
                "io.lettuce.core.RedisConnectionException: Unable to connect to redis cluster slot partition",
                IncidentSeverity.MEDIUM,
                "engineer",
                "engineer"
        ));

        mockMvc.perform(post("/api/v1/incidents/" + created.id() + "/ai/analyze")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.category").value("REDIS_CACHE_PARTITION_OR_OOM"))
                .andExpect(jsonPath("$.runbookCommands", hasItem(containsString("redis-cli info memory"))));
    }

    @Test
    void historicalRag_ShouldSurfacePastResolvedIncidentAndResolutionNotes() throws Exception {
        // 1. Create a past resolved incident with proven fix notes
        IncidentResponse pastIncident = incidentService.createIncident(new CreateIncidentRequest(
                "Payment Service HikariCP Timeout",
                "Payment gateway transactions failing with database connection timeout",
                "payment-service",
                "HikariPool-1 - Connection is not available, request timed out after 30000ms",
                IncidentSeverity.CRITICAL,
                "engineer",
                "engineer"
        ));

        incidentService.updateIncident(pastIncident.id(), new UpdateIncidentRequest(
                null,
                null,
                null,
                null,
                null,
                IncidentStatus.INVESTIGATING,
                null,
                null,
                "engineer",
                "Investigating pool size"
        ));

        incidentService.updateIncident(pastIncident.id(), new UpdateIncidentRequest(
                null,
                null,
                null,
                null,
                null,
                IncidentStatus.RESOLVED,
                null,
                "Increased Hikari maximum-pool-size to 40 and added composite index on (merchant_id, created_at)",
                "engineer",
                "Resolved by scaling pool and adding index"
        ));

        // 2. Create a new incident with similar symptoms and same service
        IncidentResponse newIncident = incidentService.createIncident(new CreateIncidentRequest(
                "Checkout Connection Timeout Spike",
                "Checkout API threads timing out on database connection pool acquisition",
                "payment-service",
                "HikariPool-1 - Connection is not available, request timed out after 30000ms",
                IncidentSeverity.HIGH,
                "engineer",
                "engineer"
        ));

        // 3. Query similar incidents via RAG endpoint
        mockMvc.perform(get("/api/v1/incidents/" + newIncident.id() + "/ai/similar")
                        .header("Authorization", "Bearer " + engineerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(pastIncident.id().toString()))
                .andExpect(jsonPath("$[0].similarityScore", greaterThanOrEqualTo(0.50)))
                .andExpect(jsonPath("$[0].resolutionNotes", containsString("Increased Hikari maximum-pool-size to 40")));

        // 4. Verify AI analysis incorporates the historical resolution
        mockMvc.perform(post("/api/v1/incidents/" + newIncident.id() + "/ai/analyze")
                        .header("Authorization", "Bearer " + engineerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.similarIncidents", hasSize(1)))
                .andExpect(jsonPath("$.immediateMitigations[0]", containsString("Historical Proven Fix")));
    }

    @Test
    void generateIncidentSummary_ShouldProduceMttrAndExecutiveReport() throws Exception {
        IncidentResponse created = incidentService.createIncident(new CreateIncidentRequest(
                "Kafka Ingestion Pipeline Delay",
                "Consumers experiencing high lag due to deserialization retry loop",
                "ingestion-service",
                "org.apache.kafka.common.errors.RecordTooLargeException: Message size exceeds max.poll.records",
                IncidentSeverity.HIGH,
                "engineer",
                "engineer"
        ));

        mockMvc.perform(get("/api/v1/incidents/" + created.id() + "/ai/summary")
                        .header("Authorization", "Bearer " + viewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incidentId").value(created.id().toString()))
                .andExpect(jsonPath("$.title").value("Kafka Ingestion Pipeline Delay"))
                .andExpect(jsonPath("$.executiveSummary", notNullValue()))
                .andExpect(jsonPath("$.duration", notNullValue()))
                .andExpect(jsonPath("$.timelineHighlights", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.fullMarkdownReport", containsString("# Incident Post-Mortem Report")));
    }

    @Test
    void applyAiResolution_ShouldUpdateNotesAndResolveIncident() throws Exception {
        IncidentResponse created = incidentService.createIncident(new CreateIncidentRequest(
                "Billing Notification Deadlock",
                "Deadlock detected on notifications table during invoice finalization",
                "billing-service",
                "PSQLException: ERROR: deadlock detected",
                IncidentSeverity.HIGH,
                "engineer",
                "engineer"
        ));

        // Advance to INVESTIGATING so it can transition to RESOLVED
        incidentService.updateIncident(created.id(), new UpdateIncidentRequest(
                null,
                null,
                null,
                null,
                null,
                IncidentStatus.INVESTIGATING,
                null,
                null,
                "engineer",
                "Investigating deadlock"
        ));

        ApplyResolutionRequest applyRequest = new ApplyResolutionRequest(
                "Acquired explicit advisory lock before batch update and sorted update keys to prevent cyclic wait.",
                "Applied AI remediation recommendation",
                true
        );

        mockMvc.perform(post("/api/v1/incidents/" + created.id() + "/ai/apply-resolution")
                        .header("Authorization", "Bearer " + engineerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(applyRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolutionNotes", containsString("Acquired explicit advisory lock")))
                .andExpect(jsonPath("$.resolvedAt", notNullValue()));

        var reloaded = incidentRepository.findById(created.id()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(IncidentStatus.RESOLVED);
        assertThat(reloaded.getResolutionNotes()).contains("advisory lock");
    }

    @Test
    void rbac_ViewerCannotTriggerAnalysisOrApplyResolution() throws Exception {
        IncidentResponse created = incidentService.createIncident(new CreateIncidentRequest(
                "Search Cluster Latency",
                "Search queries timing out",
                "search-service",
                null,
                IncidentSeverity.LOW,
                null,
                "admin"
        ));

        // Viewer should receive 403 Forbidden for POST /analyze
        mockMvc.perform(post("/api/v1/incidents/" + created.id() + "/ai/analyze")
                        .header("Authorization", "Bearer " + viewerToken))
                .andExpect(status().isForbidden());

        // Viewer should receive 403 Forbidden for POST /apply-resolution
        ApplyResolutionRequest request = new ApplyResolutionRequest("Notes", "Comment", false);
        mockMvc.perform(post("/api/v1/incidents/" + created.id() + "/ai/apply-resolution")
                        .header("Authorization", "Bearer " + viewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());

        // Viewer CAN view similar incidents and summary
        mockMvc.perform(get("/api/v1/incidents/" + created.id() + "/ai/similar")
                        .header("Authorization", "Bearer " + viewerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/incidents/" + created.id() + "/ai/summary")
                        .header("Authorization", "Bearer " + viewerToken))
                .andExpect(status().isOk());
    }
}
