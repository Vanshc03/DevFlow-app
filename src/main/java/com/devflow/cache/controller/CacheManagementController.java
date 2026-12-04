package com.devflow.cache.controller;

import com.devflow.cache.dto.CacheKeyInfo;
import com.devflow.cache.dto.CacheStatusResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/cache")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class CacheManagementController {

    private final CacheManager cacheManager;
    private final Optional<RedisConnectionFactory> redisConnectionFactory;
    private final Optional<RedisTemplate<String, Object>> redisTemplate;

    @Value("${spring.data.redis.host:localhost}")
    private String redisHost;

    @Value("${spring.data.redis.port:6379}")
    private int redisPort;

    @GetMapping("/status")
    public ResponseEntity<CacheStatusResponse> getCacheStatus() {
        boolean redisAlive = false;
        long totalKeys = 0;
        Map<String, Long> keysPerCache = new HashMap<>();

        if (redisConnectionFactory.isPresent()) {
            try (RedisConnection connection = redisConnectionFactory.get().getConnection()) {
                String ping = connection.ping();
                redisAlive = "PONG".equalsIgnoreCase(ping);
            } catch (Exception e) {
                log.debug("Redis connection check failed: {}", e.getMessage());
                redisAlive = false;
            }
        }

        List<String> cacheNames = new ArrayList<>(cacheManager.getCacheNames());
        if (cacheNames.isEmpty()) {
            cacheNames = List.of("incidents", "incident-stats", "incident-history");
        }

        if (redisAlive && redisTemplate.isPresent()) {
            try {
                for (String name : cacheNames) {
                    Set<String> keys = redisTemplate.get().keys(name + "*");
                    long count = keys != null ? keys.size() : 0;
                    keysPerCache.put(name, count);
                    totalKeys += count;
                }
            } catch (Exception e) {
                log.debug("Failed to count redis keys: {}", e.getMessage());
            }
        }

        String provider = redisAlive ? "Redis (" + redisHost + ":" + redisPort + ")" : "Simple / In-Memory (Fallback)";
        String status = redisAlive ? "CONNECTED" : "FALLBACK";

        CacheStatusResponse response = new CacheStatusResponse(
                status,
                provider,
                cacheNames,
                totalKeys,
                keysPerCache,
                redisHost,
                redisPort
        );

        return ResponseEntity.ok(response);
    }

    @PostMapping("/clear")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER')")
    public ResponseEntity<Map<String, Object>> clearCache(
            @RequestParam(required = false) String cacheName) {
        if (cacheName != null && !cacheName.isBlank()) {
            Cache cache = cacheManager.getCache(cacheName.trim());
            if (cache != null) {
                cache.clear();
                log.info("Cleared cache '{}'", cacheName);
                return ResponseEntity.ok(Map.of(
                        "message", "Cache '" + cacheName + "' cleared successfully",
                        "cacheName", cacheName
                ));
            } else {
                return ResponseEntity.badRequest().body(Map.of(
                        "error", "Cache '" + cacheName + "' not found"
                ));
            }
        }

        for (String name : cacheManager.getCacheNames()) {
            Cache cache = cacheManager.getCache(name);
            if (cache != null) {
                cache.clear();
            }
        }
        log.info("Cleared all application caches");
        return ResponseEntity.ok(Map.of("message", "All caches cleared successfully"));
    }

    @DeleteMapping("/incidents/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> evictIncident(@PathVariable UUID id) {
        Cache cache = cacheManager.getCache("incidents");
        if (cache != null) {
            cache.evict(id);
            log.info("Evicted incident {} from cache", id);
        }
        return ResponseEntity.ok(Map.of(
                "message", "Incident evicted from cache",
                "incidentId", id.toString()
        ));
    }

    @GetMapping("/keys")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER')")
    public ResponseEntity<List<CacheKeyInfo>> getCacheKeys() {
        List<CacheKeyInfo> result = new ArrayList<>();
        if (redisTemplate.isPresent()) {
            try {
                for (String cacheName : cacheManager.getCacheNames()) {
                    Set<String> keys = redisTemplate.get().keys(cacheName + "*");
                    if (keys != null) {
                        for (String k : keys) {
                            Long ttl = redisTemplate.get().getExpire(k);
                            result.add(new CacheKeyInfo(cacheName, k, ttl));
                        }
                    }
                }
            } catch (Exception e) {
                log.debug("Could not inspect keys from redis: {}", e.getMessage());
            }
        }
        return ResponseEntity.ok(result);
    }
}
