package com.example.todoapi.health;

import com.example.todoapi.dto.ApiResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

@RestController
@RequestMapping("/api/health")
@RequiredArgsConstructor
@Slf4j
public class RedisHealthIndicator {

    private final RedisConnectionFactory redisConnectionFactory;
    private final RedisTemplate<String, Object> redisTemplate;

    @GetMapping("/redis")
    public ResponseEntity<ApiResponseDto<Map<String, Object>>> checkRedisHealth() {
        Map<String, Object> healthInfo = new HashMap<>();
        
        try {
            // Redis 연결 테스트
            RedisConnection connection = redisConnectionFactory.getConnection();
            
            if (connection == null) {
                healthInfo.put("status", "DOWN");
                healthInfo.put("error", "Redis 연결을 가져올 수 없습니다.");
                return ResponseEntity.ok(ApiResponseDto.success(healthInfo));
            }

            // PING 명령으로 연결 상태 확인
            String pong = connection.ping();
            if (!"PONG".equals(pong)) {
                healthInfo.put("status", "DOWN");
                healthInfo.put("error", "Redis PING 응답 실패: " + pong);
                return ResponseEntity.ok(ApiResponseDto.success(healthInfo));
            }

            // Redis 정보 수집
            Properties info = connection.info();
            String redisVersion = info.getProperty("redis_version", "unknown");
            String usedMemory = info.getProperty("used_memory_human", "unknown");
            String connectedClients = info.getProperty("connected_clients", "unknown");
            Long dbSize = connection.dbSize();

            connection.close();

            healthInfo.put("status", "UP");
            healthInfo.put("version", redisVersion);
            healthInfo.put("used_memory", usedMemory);
            healthInfo.put("connected_clients", connectedClients);
            healthInfo.put("db_size", dbSize);
            healthInfo.put("connection_status", "Connected");

            return ResponseEntity.ok(ApiResponseDto.success(healthInfo));

        } catch (Exception e) {
            log.warn("Redis 헬스체크 실패", e);
            healthInfo.put("status", "DOWN");
            healthInfo.put("error", e.getMessage());
            healthInfo.put("connection_status", "Connection Failed");
            return ResponseEntity.ok(ApiResponseDto.success(healthInfo));
        }
    }
}