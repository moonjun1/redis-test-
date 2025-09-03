package com.example.todoapi.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.cache.interceptor.CacheResolver;
import org.springframework.cache.interceptor.KeyGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.RedisConnectionFailureException;

@Configuration
@EnableCaching
@Slf4j
public class CacheFallbackConfig implements CachingConfigurer {

    private final CacheManager redisCacheManager;
    private final CacheManager fallbackCacheManager;

    public CacheFallbackConfig(CacheManager redisCacheManager) {
        this.redisCacheManager = redisCacheManager;
        this.fallbackCacheManager = new ConcurrentMapCacheManager("todos", "todo");
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            @Override
            public void handleCacheGetError(RuntimeException exception, Cache cache, Object key) {
                log.warn("캐시 조회 실패, fallback 캐시 사용: cache={}, key={}, error={}", 
                        cache.getName(), key, exception.getMessage());
                
                if (isRedisConnectionError(exception)) {
                    // Redis 연결 실패 시 로컬 캐시에서 조회 시도
                    Cache fallbackCache = fallbackCacheManager.getCache(cache.getName());
                    if (fallbackCache != null) {
                        Cache.ValueWrapper value = fallbackCache.get(key);
                        log.debug("Fallback 캐시에서 조회: cache={}, key={}, found={}", 
                                cache.getName(), key, value != null);
                    }
                }
            }

            @Override
            public void handleCachePutError(RuntimeException exception, Cache cache, Object key, Object value) {
                log.warn("캐시 저장 실패, fallback 캐시에 저장: cache={}, key={}, error={}", 
                        cache.getName(), key, exception.getMessage());
                
                if (isRedisConnectionError(exception)) {
                    // Redis 연결 실패 시 로컬 캐시에 저장
                    Cache fallbackCache = fallbackCacheManager.getCache(cache.getName());
                    if (fallbackCache != null) {
                        try {
                            fallbackCache.put(key, value);
                            log.debug("Fallback 캐시에 저장 완료: cache={}, key={}", cache.getName(), key);
                        } catch (Exception e) {
                            log.error("Fallback 캐시 저장 실패", e);
                        }
                    }
                }
            }

            @Override
            public void handleCacheEvictError(RuntimeException exception, Cache cache, Object key) {
                log.warn("캐시 삭제 실패, fallback 캐시에서 삭제: cache={}, key={}, error={}", 
                        cache.getName(), key, exception.getMessage());
                
                if (isRedisConnectionError(exception)) {
                    Cache fallbackCache = fallbackCacheManager.getCache(cache.getName());
                    if (fallbackCache != null) {
                        try {
                            fallbackCache.evict(key);
                            log.debug("Fallback 캐시에서 삭제 완료: cache={}, key={}", cache.getName(), key);
                        } catch (Exception e) {
                            log.error("Fallback 캐시 삭제 실패", e);
                        }
                    }
                }
            }

            @Override
            public void handleCacheClearError(RuntimeException exception, Cache cache) {
                log.warn("캐시 전체 삭제 실패, fallback 캐시 클리어: cache={}, error={}", 
                        cache.getName(), exception.getMessage());
                
                if (isRedisConnectionError(exception)) {
                    Cache fallbackCache = fallbackCacheManager.getCache(cache.getName());
                    if (fallbackCache != null) {
                        try {
                            fallbackCache.clear();
                            log.debug("Fallback 캐시 클리어 완료: cache={}", cache.getName());
                        } catch (Exception e) {
                            log.error("Fallback 캐시 클리어 실패", e);
                        }
                    }
                }
            }

            private boolean isRedisConnectionError(RuntimeException exception) {
                return exception instanceof RedisConnectionFailureException ||
                       exception.getCause() instanceof RedisConnectionFailureException ||
                       exception.getMessage().contains("Redis connection failed");
            }
        };
    }

    @Bean
    @Primary
    public CacheManager hybridCacheManager() {
        return new HybridCacheManager(redisCacheManager, fallbackCacheManager);
    }

    public static class HybridCacheManager implements CacheManager {
        private final CacheManager primary;
        private final CacheManager fallback;

        public HybridCacheManager(CacheManager primary, CacheManager fallback) {
            this.primary = primary;
            this.fallback = fallback;
        }

        @Override
        public Cache getCache(String name) {
            try {
                Cache primaryCache = primary.getCache(name);
                if (primaryCache != null) {
                    return new HybridCache(primaryCache, fallback.getCache(name));
                }
            } catch (Exception e) {
                log.warn("Primary 캐시 접근 실패, fallback 사용: {}", e.getMessage());
            }
            return fallback.getCache(name);
        }

        @Override
        public java.util.Collection<String> getCacheNames() {
            try {
                return primary.getCacheNames();
            } catch (Exception e) {
                log.warn("Primary 캐시 이름 조회 실패, fallback 사용: {}", e.getMessage());
                return fallback.getCacheNames();
            }
        }
    }

    public static class HybridCache implements Cache {
        private final Cache primary;
        private final Cache fallback;

        public HybridCache(Cache primary, Cache fallback) {
            this.primary = primary;
            this.fallback = fallback;
        }

        @Override
        public String getName() {
            return primary.getName();
        }

        @Override
        public Object getNativeCache() {
            return primary.getNativeCache();
        }

        @Override
        public ValueWrapper get(Object key) {
            try {
                ValueWrapper value = primary.get(key);
                if (value != null) {
                    // Primary에서 찾은 경우 fallback에도 동기화
                    if (fallback != null) {
                        fallback.put(key, value.get());
                    }
                }
                return value;
            } catch (Exception e) {
                log.warn("Primary 캐시 조회 실패, fallback 사용: key={}, error={}", key, e.getMessage());
                return fallback != null ? fallback.get(key) : null;
            }
        }

        @Override
        public <T> T get(Object key, Class<T> type) {
            try {
                T value = primary.get(key, type);
                if (value != null && fallback != null) {
                    fallback.put(key, value);
                }
                return value;
            } catch (Exception e) {
                log.warn("Primary 캐시 조회 실패, fallback 사용: key={}, type={}, error={}", 
                        key, type.getSimpleName(), e.getMessage());
                return fallback != null ? fallback.get(key, type) : null;
            }
        }

        @Override
        public <T> T get(Object key, java.util.concurrent.Callable<T> valueLoader) {
            try {
                return primary.get(key, valueLoader);
            } catch (Exception e) {
                log.warn("Primary 캐시 get with loader 실패, fallback 사용: key={}, error={}", key, e.getMessage());
                return fallback != null ? fallback.get(key, valueLoader) : null;
            }
        }

        @Override
        public void put(Object key, Object value) {
            try {
                primary.put(key, value);
                // Primary 성공 시 fallback에도 저장
                if (fallback != null) {
                    fallback.put(key, value);
                }
            } catch (Exception e) {
                log.warn("Primary 캐시 저장 실패, fallback만 사용: key={}, error={}", key, e.getMessage());
                if (fallback != null) {
                    fallback.put(key, value);
                }
            }
        }

        @Override
        public void evict(Object key) {
            try {
                primary.evict(key);
            } catch (Exception e) {
                log.warn("Primary 캐시 삭제 실패: key={}, error={}", key, e.getMessage());
            }
            
            if (fallback != null) {
                try {
                    fallback.evict(key);
                } catch (Exception e) {
                    log.warn("Fallback 캐시 삭제 실패: key={}, error={}", key, e.getMessage());
                }
            }
        }

        @Override
        public void clear() {
            try {
                primary.clear();
            } catch (Exception e) {
                log.warn("Primary 캐시 클리어 실패: error={}", e.getMessage());
            }
            
            if (fallback != null) {
                try {
                    fallback.clear();
                } catch (Exception e) {
                    log.warn("Fallback 캐시 클리어 실패: error={}", e.getMessage());
                }
            }
        }
    }
}