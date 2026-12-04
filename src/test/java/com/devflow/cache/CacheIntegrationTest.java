package com.devflow.cache;

import com.devflow.cache.dto.CacheStatusResponse;
import com.devflow.cache.ratelimit.RedisRateLimiterService;
import com.devflow.incident.dto.CreateIncidentRequest;
import com.devflow.incident.dto.IncidentResponse;
import com.devflow.incident.dto.IncidentStatsResponse;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class CacheIntegrationTest {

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
    private CacheManager cacheManager;

    @Autowired
    private RedisRateLimiterService rateLimiterService;

    @MockitoBean
    private IncidentEventProducer incidentEventProducer;

    private String adminToken;
    private String engineerToken;
    private String viewerToken;

    @BeforeEach
    void setUp() {
        incidentRepository.deleteAll();

        // Evict all caches before each test
        for (String name : cacheManager.getCacheNames()) {
            Cache cache = cacheManager.getCache(name);
            if (cache != null) {
                cache.clear();
            }
        }

        User admin = userRepository.findByUsername("admin").orElseGet(() ->
                userRepository.save(User.builder()
                        .username("admin")
                        .email("admin@test.local")
                        .password("pass")
                        .fullName("Admin")
                        .role(Role.ADMIN)
                        .enabled(true)
                        .build())
        );

        User engineer = userRepository.findByUsername("engineer").orElseGet(() ->
                userRepository.save(User.builder()
                        .username("engineer")
                        .email("engineer@test.local")
                        .password("pass")
                        .fullName("Engineer")
                        .role(Role.ENGINEER)
                        .enabled(true)
                        .build())
        );

        User viewer = userRepository.findByUsername("viewer").orElseGet(() ->
                userRepository.save(User.builder()
                        .username("viewer")
                        .email("viewer@test.local")
                        .password("pass")
                        .fullName("Viewer")
                        .role(Role.VIEWER)
                        .enabled(true)
                        .build())
        );

        adminToken = "Bearer " + jwtService.generateToken(admin);
        engineerToken = "Bearer " + jwtService.generateToken(engineer);
        viewerToken = "Bearer " + jwtService.generateToken(viewer);
    }

    @Test
    void getIncidentById_ShouldPopulateCacheAndEvictOnUpdate() {
        CreateIncidentRequest createReq = new CreateIncidentRequest(
                "Redis latency spike",
                "Redis latency increased to >100ms on shard 1",
                "redis-cache",
                null,
                IncidentSeverity.HIGH,
                "engineer",
                "engineer"
        );
        IncidentResponse created = incidentService.createIncident(createReq);
        UUID id = created.id();

        Cache incidentsCache = cacheManager.getCache("incidents");
        assertThat(incidentsCache).isNotNull();

        // Before lookup, cache should be empty for this ID
        assertThat(incidentsCache.get(id)).isNull();

        // First lookup - populates cache
        IncidentResponse fetched1 = incidentService.getIncidentById(id);
        assertThat(fetched1).isNotNull();
        assertThat(incidentsCache.get(id)).isNotNull();
        assertThat(((IncidentResponse) incidentsCache.get(id).get()).title()).isEqualTo("Redis latency spike");

        // Update incident - should evict from cache
        UpdateIncidentRequest updateReq = new UpdateIncidentRequest(
                "Redis latency spike - Mitigated",
                null,
                null,
                null,
                null,
                IncidentStatus.INVESTIGATING,
                null,
                null,
                "engineer",
                "Investigating shard memory"
        );
        incidentService.updateIncident(id, updateReq);

        // Cache should be evicted
        assertThat(incidentsCache.get(id)).isNull();

        // Subsequent lookup repopulates cache with updated data
        IncidentResponse fetched2 = incidentService.getIncidentById(id);
        assertThat(fetched2.title()).isEqualTo("Redis latency spike - Mitigated");
        assertThat(incidentsCache.get(id)).isNotNull();

        // Delete incident - evicts from cache
        incidentService.deleteIncident(id);
        assertThat(incidentsCache.get(id)).isNull();
    }

    @Test
    void getIncidentStats_ShouldCacheSummaryAndEvictOnNewIncident() {
        Cache statsCache = cacheManager.getCache("incident-stats");
        assertThat(statsCache).isNotNull();

        // Initial fetch computes and caches
        IncidentStatsResponse stats1 = incidentService.getIncidentStats();
        assertThat(stats1.totalCount()).isEqualTo(0);
        assertThat(statsCache.get("summary")).isNotNull();

        // Create incident - should evict the stats cache
        incidentService.createIncident(new CreateIncidentRequest(
                "Kafka Consumer Lag",
                "Lag exceeding 10000 msgs",
                "order-service",
                null,
                IncidentSeverity.CRITICAL,
                "admin",
                "admin"
        ));

        // Stats cache should be evicted
        assertThat(statsCache.get("summary")).isNull();

        // Next fetch recomputes and caches with new total
        IncidentStatsResponse stats2 = incidentService.getIncidentStats();
        assertThat(stats2.totalCount()).isEqualTo(1);
        assertThat(stats2.criticalCount()).isEqualTo(1);
        assertThat(statsCache.get("summary")).isNotNull();
    }

    @Test
    void getStatsEndpoint_ShouldReturnValidStats() throws Exception {
        incidentService.createIncident(new CreateIncidentRequest(
                "Auth Timeout",
                "Auth service timing out",
                "auth-service",
                null,
                IncidentSeverity.HIGH,
                "engineer",
                "engineer"
        ));

        mockMvc.perform(get("/api/v1/incidents/stats")
                        .header("Authorization", viewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.highCount").value(1))
                .andExpect(jsonPath("$.openCount").value(1));
    }

    @Test
    void cacheManagementEndpoints_ShouldProvideStatusAndClearCache() throws Exception {
        // Status endpoint accessible to authenticated users
        mockMvc.perform(get("/api/v1/cache/status")
                        .header("Authorization", viewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").isNotEmpty())
                .andExpect(jsonPath("$.activeCaches").isArray());

        // Clear cache endpoint restricted to ADMIN / ENGINEER
        mockMvc.perform(post("/api/v1/cache/clear")
                        .header("Authorization", viewerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/cache/clear")
                        .header("Authorization", engineerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("All caches cleared successfully"));
    }

    @Test
    void rateLimiter_ShouldAllowRequestsUnderLimit() {
        String testIp = "192.168.1.100";
        boolean first = rateLimiterService.tryAcquire("test-limit", testIp, 5, 60);
        assertThat(first).isTrue();
    }

    @Test
    void redisJsonSerialization_ShouldRoundTripIncidentResponseAndStats() {
        org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer<Object> serializer =
                new org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer<>(
                        com.devflow.cache.config.RedisConfig.createRedisObjectMapper(),
                        Object.class
                );

        IncidentResponse response = new IncidentResponse(
                UUID.randomUUID(),
                "API Gateway 502",
                "Bad Gateway on nginx upstream",
                "api-gateway",
                "502 Bad Gateway",
                IncidentSeverity.CRITICAL,
                IncidentStatus.OPEN,
                "admin",
                null,
                java.time.Instant.now(),
                java.time.Instant.now(),
                null
        );

        byte[] bytes = serializer.serialize(response);
        assertThat(bytes).isNotEmpty();

        Object deserialized = serializer.deserialize(bytes);
        assertThat(deserialized).isInstanceOf(IncidentResponse.class);
        IncidentResponse deserializedResponse = (IncidentResponse) deserialized;
        assertThat(deserializedResponse.id()).isEqualTo(response.id());
        assertThat(deserializedResponse.title()).isEqualTo("API Gateway 502");

        IncidentStatsResponse stats = new IncidentStatsResponse(10, 3, 2, 1, 4, 3, 1);
        byte[] statsBytes = serializer.serialize(stats);
        Object deserializedStats = serializer.deserialize(statsBytes);
        assertThat(deserializedStats).isInstanceOf(IncidentStatsResponse.class);
        assertThat(((IncidentStatsResponse) deserializedStats).totalCount()).isEqualTo(10);
    }
}
