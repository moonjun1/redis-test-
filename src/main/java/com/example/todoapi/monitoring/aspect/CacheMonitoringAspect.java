package com.example.todoapi.monitoring.aspect;

import com.example.todoapi.monitoring.service.CacheMonitoringService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

@Aspect
@Component
@RequiredArgsConstructor
@Slf4j
public class CacheMonitoringAspect {
    
    private final CacheMonitoringService cacheMonitoringService;
    private final CacheManager cacheManager;
    
    @Around("@annotation(org.springframework.cache.annotation.Cacheable)")
    public Object monitorCacheable(ProceedingJoinPoint joinPoint) throws Throwable {
        Method method = ((org.aspectj.lang.reflect.MethodSignature) joinPoint.getSignature()).getMethod();
        Cacheable cacheable = AnnotationUtils.findAnnotation(method, Cacheable.class);
        
        if (cacheable == null) {
            return joinPoint.proceed();
        }

        String cacheName = cacheable.value().length > 0 ? cacheable.value()[0] : "default";
        String cacheKey = generateCacheKey(joinPoint, cacheable);
        
        // 실행 전 캐시 상태 확인
        boolean cacheHitBefore = isCacheHit(cacheName, cacheKey);
        
        // 메서드 실행 시간 측정
        long startTime = System.currentTimeMillis();
        Object result = joinPoint.proceed();
        long executionTime = System.currentTimeMillis() - startTime;
        
        // 실행 후 캐시 상태 확인 (캐시에 새로 저장되었는지)
        boolean cacheHitAfter = isCacheHit(cacheName, cacheKey);
        
        if (cacheHitBefore) {
            cacheMonitoringService.recordCacheHit();
            log.debug("캐시 히트: {}:{} (실행시간: {}ms)", cacheName, cacheKey, executionTime);
        } else {
            cacheMonitoringService.recordCacheMiss();
            log.debug("캐시 미스: {}:{} (실행시간: {}ms, 새 캐시 생성: {})", 
                    cacheName, cacheKey, executionTime, cacheHitAfter);
        }
        
        return result;
    }
    
    private String generateCacheKey(ProceedingJoinPoint joinPoint, Cacheable cacheable) {
        Object[] args = joinPoint.getArgs();
        String key = cacheable.key();
        
        if (key.isEmpty()) {
            if (args.length == 0) {
                return "all";
            } else if (args.length == 1) {
                return args[0].toString();
            } else {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < args.length; i++) {
                    if (i > 0) sb.append("_");
                    sb.append(args[i].toString());
                }
                return sb.toString();
            }
        } else {
            // SpEL 표현식 간단 처리
            if (key.startsWith("#") && args.length > 0) {
                if (key.equals("#id") || key.equals("#root.args[0]")) {
                    return args[0].toString();
                }
            }
            return key.replace("'", "");
        }
    }
    
    private boolean isCacheHit(String cacheName, String cacheKey) {
        try {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache != null) {
                Cache.ValueWrapper wrapper = cache.get(cacheKey);
                return wrapper != null;
            }
        } catch (Exception e) {
            log.warn("캐시 상태 확인 실패: {}:{}", cacheName, cacheKey, e);
        }
        return false;
    }
}