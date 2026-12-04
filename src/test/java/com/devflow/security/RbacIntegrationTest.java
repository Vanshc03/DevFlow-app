package com.devflow.security;

import com.devflow.incident.dto.CreateIncidentRequest;
import com.devflow.incident.model.Incident;
import com.devflow.incident.model.IncidentSeverity;
import com.devflow.incident.model.IncidentStatus;
import com.devflow.incident.repository.IncidentRepository;
import com.devflow.security.dto.LoginRequest;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class RbacIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IncidentEventProducer incidentEventProducer;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IncidentRepository incidentRepository;

    private String adminToken;
    private String engineerToken;
    private String viewerToken;

    @BeforeEach
    void setUp() throws Exception {
        adminToken = loginAndGetToken("admin", "admin123");
        engineerToken = loginAndGetToken("engineer", "engineer123");
        viewerToken = loginAndGetToken("viewer", "viewer123");
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        LoginRequest loginRequest = new LoginRequest(username, password);
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("token").asText();
    }

    @Test
    void viewer_CanReadIncidents() throws Exception {
        mockMvc.perform(get("/api/v1/incidents")
                        .header("Authorization", "Bearer " + viewerToken))
                .andExpect(status().isOk());
    }

    @Test
    void viewer_CannotCreateIncident_ShouldReturnForbidden() throws Exception {
        CreateIncidentRequest request = new CreateIncidentRequest(
                "Unauthorized test",
                "Viewer trying to create incident",
                "service",
                null,
                IncidentSeverity.LOW,
                null,
                null
        );

        mockMvc.perform(post("/api/v1/incidents")
                        .header("Authorization", "Bearer " + viewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    void engineer_CanCreateIncident() throws Exception {
        CreateIncidentRequest request = new CreateIncidentRequest(
                "Incident by engineer",
                "Engineer reported incident",
                "payment-service",
                null,
                IncidentSeverity.HIGH,
                "engineer",
                null
        );

        mockMvc.perform(post("/api/v1/incidents")
                        .header("Authorization", "Bearer " + engineerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Incident by engineer"));
    }

    @Test
    void engineer_CannotDeleteIncident_ShouldReturnForbidden() throws Exception {
        Incident incident = incidentRepository.save(Incident.builder()
                .title("To be protected")
                .description("Protected incident")
                .severity(IncidentSeverity.LOW)
                .status(IncidentStatus.OPEN)
                .build());

        mockMvc.perform(delete("/api/v1/incidents/" + incident.getId())
                        .header("Authorization", "Bearer " + engineerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void admin_CanDeleteIncident() throws Exception {
        Incident incident = incidentRepository.save(Incident.builder()
                .title("To be deleted by admin")
                .description("Deletable incident")
                .severity(IncidentSeverity.LOW)
                .status(IncidentStatus.OPEN)
                .build());

        mockMvc.perform(delete("/api/v1/incidents/" + incident.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }
}
