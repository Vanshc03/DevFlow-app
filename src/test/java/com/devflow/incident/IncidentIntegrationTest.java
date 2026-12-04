package com.devflow.incident;

import com.devflow.incident.dto.CreateIncidentRequest;
import com.devflow.incident.dto.UpdateIncidentRequest;
import com.devflow.incident.model.IncidentSeverity;
import com.devflow.incident.model.IncidentStatus;
import com.devflow.incident.repository.IncidentRepository;
import com.devflow.security.jwt.JwtService;
import com.devflow.security.model.Role;
import com.devflow.security.model.User;
import com.devflow.security.repository.UserRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import com.devflow.kafka.producer.IncidentEventProducer;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class IncidentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IncidentEventProducer incidentEventProducer;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IncidentRepository incidentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    private String authHeader;

    @BeforeEach
    void setUp() {
        incidentRepository.deleteAll();
        User admin = userRepository.findByUsername("admin").orElseGet(() ->
                userRepository.save(User.builder()
                        .username("admin")
                        .email("admin@test.local")
                        .password("pass")
                        .fullName("DevFlow Admin")
                        .role(Role.ADMIN)
                        .enabled(true)
                        .build())
        );
        authHeader = "Bearer " + jwtService.generateToken(admin);
    }

    @Test
    void createIncident_ShouldReturnCreatedIncident() throws Exception {
        CreateIncidentRequest request = new CreateIncidentRequest(
                "Database connection pool exhausted",
                "High latency on /api/checkout and timeouts connecting to Postgres",
                "checkout-service",
                "HikariPool-1 - Connection is not available, request timed out after 30000ms",
                IncidentSeverity.CRITICAL,
                "alice",
                "system-alert"
        );

        mockMvc.perform(post("/api/v1/incidents")
                        .header("Authorization", authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.title").value("Database connection pool exhausted"))
                .andExpect(jsonPath("$.severity").value("CRITICAL"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.owner").value("alice"))
                .andExpect(jsonPath("$.serviceName").value("checkout-service"));
    }

    @Test
    void createIncident_WhenTitleIsBlank_ShouldReturnBadRequest() throws Exception {
        CreateIncidentRequest invalidRequest = new CreateIncidentRequest(
                "",
                "Description with missing title",
                "auth-service",
                null,
                IncidentSeverity.HIGH,
                null,
                null
        );

        mockMvc.perform(post("/api/v1/incidents")
                        .header("Authorization", authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").value("Title is required"));
    }

    @Test
    void updateIncident_ShouldTransitionStatusAndTrackHistory() throws Exception {
        // 1. Create incident
        CreateIncidentRequest createReq = new CreateIncidentRequest(
                "Redis cache failure",
                "High CPU on redis cluster nodes",
                "cache-service",
                "OOM command not allowed when used memory > 'maxmemory'",
                IncidentSeverity.HIGH,
                "bob",
                "bob"
        );

        MvcResult createResult = mockMvc.perform(post("/api/v1/incidents")
                        .header("Authorization", authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode createdNode = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String incidentId = createdNode.get("id").asText();

        // 2. Transition OPEN -> INVESTIGATING
        UpdateIncidentRequest updateReq = new UpdateIncidentRequest(
                null,
                null,
                null,
                null,
                null,
                IncidentStatus.INVESTIGATING,
                "charlie",
                null,
                "charlie",
                "Investigating memory usage spikes"
        );

        mockMvc.perform(patch("/api/v1/incidents/" + incidentId)
                        .header("Authorization", authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INVESTIGATING"))
                .andExpect(jsonPath("$.owner").value("charlie"));

        // 3. Verify history entries
        mockMvc.perform(get("/api/v1/incidents/" + incidentId + "/history")
                        .header("Authorization", authHeader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3))) // CREATED, STATUS_CHANGED, OWNER_CHANGED
                .andExpect(jsonPath("$[0].action", notNullValue()));
    }

    @Test
    void updateIncident_InvalidStateTransition_ShouldReturnBadRequest() throws Exception {
        // 1. Create incident
        CreateIncidentRequest createReq = new CreateIncidentRequest(
                "UI glitch on safari",
                "Buttons misaligned",
                "web-client",
                null,
                IncidentSeverity.LOW,
                "dev",
                "dev"
        );

        MvcResult createResult = mockMvc.perform(post("/api/v1/incidents")
                        .header("Authorization", authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn();

        String incidentId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asText();

        // 2. Transition OPEN -> CLOSED
        UpdateIncidentRequest closeReq = new UpdateIncidentRequest(
                null, null, null, null, null,
                IncidentStatus.CLOSED,
                null, "False positive", "lead", "Closed directly"
        );

        mockMvc.perform(patch("/api/v1/incidents/" + incidentId)
                        .header("Authorization", authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(closeReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        // 3. Attempt CLOSED -> INVESTIGATING (Invalid transition)
        UpdateIncidentRequest invalidTransitionReq = new UpdateIncidentRequest(
                null, null, null, null, null,
                IncidentStatus.INVESTIGATING,
                null, null, "lead", "Cannot jump directly from CLOSED to INVESTIGATING without reopening"
        );

        mockMvc.perform(patch("/api/v1/incidents/" + incidentId)
                        .header("Authorization", authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidTransitionReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Invalid status transition from CLOSED to INVESTIGATING")));
    }

    @Test
    void getIncidentById_WhenNotFound_ShouldReturn404() throws Exception {
        UUID nonExistentId = UUID.randomUUID();
        mockMvc.perform(get("/api/v1/incidents/" + nonExistentId)
                        .header("Authorization", authHeader))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString("Incident not found")));
    }
}
