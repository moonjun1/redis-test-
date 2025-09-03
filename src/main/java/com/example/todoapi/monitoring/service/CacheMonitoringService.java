package com.example.todoapi.monitoring.service;

import com.example.todoapi.monitoring.dto.CacheStatsDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicLong;

@Service
@RequiredArgsConstructor
@Slf4j
public class CacheMonitoringService {
    
    private final RedisTemplate<String, Object> redisTemplate;
    
    private final AtomicLong totalRequests = new AtomicLong(0);
    private final AtomicLong cacheHits = new AtomicLong(0);
    private final AtomicLong cacheMisses = new AtomicLong(0);
    
    public void recordCacheHit() {
        totalRequests.incrementAndGet();
        cacheHits.incrementAndGet();
        log.debug("캐시 히트 기록됨. 총 요청: {}, 캐시 히트: {}", totalRequests.get(), cacheHits.get());
    }
    
    public void recordCacheMiss() {
        totalRequests.incrementAndGet();
        cacheMisses.incrementAndGet();
        log.debug("캐시 미스 기록됨. 총 요청: {}, 캐시 미스: {}", totalRequests.get(), cacheMisses.get());
    }
    
    public CacheStatsDto getCacheStats() {
        try {
            Properties redisInfo = redisTemplate.getConnectionFactory()
                    .getConnection()
                    .info("memory");
            
            long memoryUsed = Long.parseLong(redisInfo.getProperty("used_memory", "0"));
            String memoryHuman = redisInfo.getProperty("used_memory_human", "0B");
            
            Long keyCount = redisTemplate.getConnectionFactory()
                    .getConnection()
                    .dbSize();
            
            CacheStatsDto stats = CacheStatsDto.builder()
                    .totalRequests(totalRequests.get())
                    .cacheHits(cacheHits.get())
                    .cacheMisses(cacheMisses.get())
                    .redisMemoryUsed(memoryUsed)
                    .redisMemoryHuman(memoryHuman)
                    .totalKeys(keyCount != null ? keyCount.intValue() : 0)
                    .timestamp(LocalDateTime.now())
                    .build();
            
            stats.calculateHitRate();
            return stats;
            
        } catch (Exception e) {
            log.error("캐시 통계 조회 실패", e);
            return CacheStatsDto.builder()
                    .totalRequests(totalRequests.get())
                    .cacheHits(cacheHits.get())
                    .cacheMisses(cacheMisses.get())
                    .redisMemoryUsed(0L)
                    .redisMemoryHuman("0B")
                    .totalKeys(0)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
    }
    
    public void resetStats() {
        totalRequests.set(0);
        cacheHits.set(0);
        cacheMisses.set(0);
        log.info("캐시 통계가 초기화되었습니다.");
    }
}