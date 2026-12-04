package com.devflow.cache.dto;

public record CacheKeyInfo(
        String cacheName,
        String key,
        Long ttlSeconds
) {
}
