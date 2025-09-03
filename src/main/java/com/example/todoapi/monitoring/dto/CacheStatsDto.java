package com.example.todoapi.monitoring.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CacheStatsDto {
    
    private long totalRequests;
    private long cacheHits;
    private long cacheMisses;
    private double hitRate;
    private long redisMemoryUsed;
    private String redisMemoryHuman;
    private int totalKeys;
    private LocalDateTime timestamp;
    
    public void calculateHitRate() {
        if (totalRequests > 0) {
            this.hitRate = (double) cacheHits / totalRequests * 100;
        } else {
            this.hitRate = 0.0;
        }
    }
}