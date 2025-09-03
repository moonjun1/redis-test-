package com.example.todoapi.performance;

import com.example.todoapi.dto.ApiResponseDto;
import com.example.todoapi.dto.TodoRequestDto;
import com.example.todoapi.entity.Todo;
import com.example.todoapi.monitoring.service.CacheMonitoringService;
import com.example.todoapi.service.TodoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

@RestController
@RequestMapping("/api/performance")
@RequiredArgsConstructor
@Slf4j
public class PerformanceTestController {

    private final TodoService todoService;
    private final CacheMonitoringService cacheMonitoringService;
    private final CacheManager cacheManager;

    @PostMapping("/bulk-create")
    public ResponseEntity<ApiResponseDto<String>> createBulkTodos(@RequestParam int count) {
        log.info("대량 할 일 생성 시작: {} 개", count);
        
        long startTime = System.currentTimeMillis();
        
        for (int i = 1; i <= count; i++) {
            todoService.createTodo(
                "성능 테스트 할 일 " + i,
                "대량 생성을 위한 테스트 데이터 " + i
            );
            
            if (i % 100 == 0) {
                log.info("생성 진행률: {}/{}", i, count);
            }
        }
        
        long endTime = System.currentTimeMillis();
        long duration = endTime - startTime;
        
        String message = String.format("%d개의 할 일을 %dms에 생성 완료 (평균: %.2fms/개)", 
                count, duration, (double) duration / count);
        
        log.info(message);
        
        return ResponseEntity.ok(ApiResponseDto.success(message));
    }

    @GetMapping("/benchmark/cache-vs-db")
    public ResponseEntity<ApiResponseDto<PerformanceBenchmarkResult>> benchmarkCacheVsDb(
            @RequestParam(defaultValue = "100") int iterations) {
        
        log.info("캐시 vs DB 성능 벤치마크 시작: {} 반복", iterations);
        
        // 테스트 데이터 준비
        List<Todo> testTodos = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            Todo todo = todoService.createTodo("벤치마크 테스트 " + i, "성능 측정용");
            testTodos.add(todo);
        }
        
        // 캐시 초기화
        clearAllCaches();
        
        // DB 조회 성능 측정 (캐시 미스)
        long dbTotalTime = 0;
        for (int i = 0; i < iterations; i++) {
            if (i % 10 == 0) clearAllCaches(); // 주기적으로 캐시 클리어
            
            long startTime = System.nanoTime();
            todoService.getAllTodos();
            for (Todo todo : testTodos) {
                todoService.getTodoById(todo.getId());
            }
            long endTime = System.nanoTime();
            
            dbTotalTime += (endTime - startTime);
        }
        
        // 캐시 워밍업
        todoService.getAllTodos();
        for (Todo todo : testTodos) {
            todoService.getTodoById(todo.getId());
        }
        
        // 캐시 조회 성능 측정 (캐시 히트)
        long cacheTotalTime = 0;
        for (int i = 0; i < iterations; i++) {
            long startTime = System.nanoTime();
            todoService.getAllTodos();
            for (Todo todo : testTodos) {
                todoService.getTodoById(todo.getId());
            }
            long endTime = System.nanoTime();
            
            cacheTotalTime += (endTime - startTime);
        }
        
        // 결과 계산
        double dbAvgTime = dbTotalTime / (double) iterations / 1_000_000; // ms
        double cacheAvgTime = cacheTotalTime / (double) iterations / 1_000_000; // ms
        double improvement = ((dbAvgTime - cacheAvgTime) / dbAvgTime) * 100;
        
        PerformanceBenchmarkResult result = PerformanceBenchmarkResult.builder()
                .iterations(iterations)
                .dbAverageTimeMs(dbAvgTime)
                .cacheAverageTimeMs(cacheAvgTime)
                .performanceImprovement(improvement)
                .speedupRatio(dbAvgTime / cacheAvgTime)
                .build();
        
        log.info("벤치마크 결과: DB 평균 {:.2f}ms, 캐시 평균 {:.2f}ms, 성능 향상 {:.1f}%", 
                dbAvgTime, cacheAvgTime, improvement);
        
        return ResponseEntity.ok(ApiResponseDto.success(result));
    }

    @GetMapping("/stress-test")
    public ResponseEntity<ApiResponseDto<StressTestResult>> stressTest(
            @RequestParam(defaultValue = "10") int threadCount,
            @RequestParam(defaultValue = "100") int requestsPerThread) throws InterruptedException {
        
        log.info("스트레스 테스트 시작: {} 스레드, 스레드당 {} 요청", threadCount, requestsPerThread);
        
        // 테스트 데이터 준비
        List<Todo> testTodos = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            Todo todo = todoService.createTodo("스트레스 테스트 " + i, "부하 테스트용");
            testTodos.add(todo);
        }
        
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        
        long startTime = System.currentTimeMillis();
        List<Long> executionTimes = new ArrayList<>();
        List<Exception> errors = new ArrayList<>();
        
        for (int t = 0; t < threadCount; t++) {
            executor.submit(() -> {
                try {
                    for (int r = 0; r < requestsPerThread; r++) {
                        long requestStart = System.nanoTime();
                        
                        // 다양한 API 호출 시뮬레이션
                        todoService.getAllTodos();
                        if (!testTodos.isEmpty()) {
                            Todo randomTodo = testTodos.get(r % testTodos.size());
                            todoService.getTodoById(randomTodo.getId());
                        }
                        todoService.getCompletedTodos();
                        todoService.getIncompleteTodos();
                        
                        long requestEnd = System.nanoTime();
                        synchronized (executionTimes) {
                            executionTimes.add((requestEnd - requestStart) / 1_000_000); // ms
                        }
                    }
                } catch (Exception e) {
                    synchronized (errors) {
                        errors.add(e);
                    }
                } finally {
                    latch.countDown();
                }
            });
        }
        
        latch.await();
        executor.shutdown();
        
        long totalTime = System.currentTimeMillis() - startTime;
        int totalRequests = threadCount * requestsPerThread;
        
        double avgResponseTime = executionTimes.stream()
                .mapToLong(Long::longValue)
                .average()
                .orElse(0.0);
        
        double throughput = (double) totalRequests / totalTime * 1000; // requests per second
        
        StressTestResult result = StressTestResult.builder()
                .threadCount(threadCount)
                .requestsPerThread(requestsPerThread)
                .totalRequests(totalRequests)
                .totalTimeMs(totalTime)
                .averageResponseTimeMs(avgResponseTime)
                .throughputRps(throughput)
                .errorCount(errors.size())
                .build();
        
        log.info("스트레스 테스트 완료: 총 {}ms, 평균 응답시간 {:.2f}ms, 처리량 {:.1f} RPS, 에러 {} 개", 
                totalTime, avgResponseTime, throughput, errors.size());
        
        return ResponseEntity.ok(ApiResponseDto.success(result));
    }

    @DeleteMapping("/clear-cache")
    public ResponseEntity<ApiResponseDto<String>> clearCache() {
        clearAllCaches();
        cacheMonitoringService.resetStats();
        return ResponseEntity.ok(ApiResponseDto.success("모든 캐시가 초기화되었습니다."));
    }

    private void clearAllCaches() {
        cacheManager.getCacheNames().forEach(cacheName -> {
            cacheManager.getCache(cacheName).clear();
        });
    }

    @lombok.Data
    @lombok.Builder
    public static class PerformanceBenchmarkResult {
        private int iterations;
        private double dbAverageTimeMs;
        private double cacheAverageTimeMs;
        private double performanceImprovement;
        private double speedupRatio;
    }

    @lombok.Data
    @lombok.Builder
    public static class StressTestResult {
        private int threadCount;
        private int requestsPerThread;
        private int totalRequests;
        private long totalTimeMs;
        private double averageResponseTimeMs;
        private double throughputRps;
        private int errorCount;
    }
}