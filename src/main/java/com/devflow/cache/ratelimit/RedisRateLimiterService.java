package com.devflow.cache.ratelimit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@RequiredArgsConstructor
@Slf4j
public class RedisRateLimiterService {

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * Attempts to acquire permission for a request within a time window.
     * Uses atomic Redis INCR + EXPIRE.
     * Falls back to allow (fail-open) if Redis is unavailable.
     *
     * @param keyPrefix     Rate limiter scope (e.g., "ratelimit:auth" or "ratelimit:incident")
     * @param identifier    Client identifier (e.g., IP address or username)
     * @param maxRequests   Maximum allowed requests in the given window
     * @param windowSeconds Window length in seconds
     * @return true if request is permitted, false if rate limit exceeded
     */
    public boolean tryAcquire(String keyPrefix, String identifier, int maxRequests, int windowSeconds) {
        String key = String.format("%s:%s", keyPrefix, identifier);
        try {
            Long count = stringRedisTemplate.opsForValue().increment(key);
            if (count != null && count == 1) {
                stringRedisTemplate.expire(key, Duration.ofSeconds(windowSeconds));
            }

            if (count != null && count > maxRequests) {
                log.warn("Rate limit exceeded for {}: {}/{} requests in {}s window",
                        key, count, maxRequests, windowSeconds);
                return false;
            }
            return true;
        } catch (Exception e) {
            log.warn("Redis rate limiter unavailable for key '{}' ({}). Failing open.", key, e.getMessage());
            return true;
        }
    }

    /**
     * Returns remaining requests allowed in current window.
     */
    public long getRemainingRequests(String keyPrefix, String identifier, int maxRequests) {
        String key = String.format("%s:%s", keyPrefix, identifier);
        try {
            String value = stringRedisTemplate.opsForValue().get(key);
            if (value == null) {
                return maxRequests;
            }
            long current = Long.parseLong(value);
            return Math.max(0, maxRequests - current);
        } catch (Exception e) {
            return maxRequests;
        }
    }
}
