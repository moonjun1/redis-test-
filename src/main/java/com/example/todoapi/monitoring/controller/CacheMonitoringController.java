package com.example.todoapi.monitoring.controller;

import com.example.todoapi.dto.ApiResponseDto;
import com.example.todoapi.monitoring.dto.CacheStatsDto;
import com.example.todoapi.monitoring.service.CacheMonitoringService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/monitoring")
@RequiredArgsConstructor
@Slf4j
public class CacheMonitoringController {
    
    private final CacheMonitoringService cacheMonitoringService;
    
    @GetMapping("/cache/stats")
    public ResponseEntity<ApiResponseDto<CacheStatsDto>> getCacheStats() {
        log.info("캐시 통계 조회 요청");
        
        CacheStatsDto stats = cacheMonitoringService.getCacheStats();
        return ResponseEntity.ok(
                ApiResponseDto.success("캐시 통계 조회 성공", stats)
        );
    }
    
    @PostMapping("/cache/reset")
    public ResponseEntity<ApiResponseDto<Void>> resetCacheStats() {
        log.info("캐시 통계 초기화 요청");
        
        cacheMonitoringService.resetStats();
        return ResponseEntity.ok(
                ApiResponseDto.success("캐시 통계 초기화 성공", null)
        );
    }
}