package com.devflow.cache.dto;

import java.util.List;
import java.util.Map;

public record CacheStatusResponse(
        String status,
        String provider,
        List<String> activeCaches,
        long totalKeyCount,
        Map<String, Long> keysPerCache,
        String host,
        int port
) {
}
