# Docker Compose 및 설정 파일

## 📋 docker-compose.yml

```yaml
version: '3.8'
services:
  # MySQL Database
  mysql:
    image: mysql:8.0
    container_name: todo-mysql
    restart: always
    environment:
      MYSQL_DATABASE: todoapp
      MYSQL_ROOT_PASSWORD: rootpassword
      MYSQL_USER: todouser
      MYSQL_PASSWORD: todopassword
    ports:
      - "3306:3306"
    volumes:
      - mysql_data:/var/lib/mysql
      - ./init.sql:/docker-entrypoint-initdb.d/init.sql
    networks:
      - todo-network
    healthcheck:
      test: ["CMD", "mysqladmin", "ping", "-h", "localhost"]
      timeout: 5s
      retries: 10

  # Redis Cache
  redis:
    image: redis:7-alpine
    container_name: todo-redis
    restart: always
    ports:
      - "6379:6379"
    volumes:
      - redis_data:/data
    networks:
      - todo-network
    healthcheck:
      test: ["CMD", "redis-cli", "ping"]
      timeout: 3s
      retries: 5

  # Redis Insight (Redis 관리 도구)
  redis-insight:
    image: redislabs/redisinsight:latest
    container_name: todo-redis-insight
    restart: always
    ports:
      - "8001:8001"
    networks:
      - todo-network
    depends_on:
      - redis

volumes:
  mysql_data:
  redis_data:

networks:
  todo-network:
    driver: bridge
```

## 🗃️ init.sql (MySQL 초기화 스크립트)

```sql
-- todoapp 데이터베이스가 없다면 생성
CREATE DATABASE IF NOT EXISTS todoapp;
USE todoapp;

-- 초기 테스트 데이터 (선택사항)
-- Spring Boot가 테이블을 자동 생성한 후에 데이터를 추가하려면
-- data.sql 파일을 사용하는 것이 좋습니다
```

## ⚙️ application.properties

```properties
# 서버 설정
server.port=8080

# 프로필 설정
spring.profiles.active=local

# MySQL 데이터베이스 설정
spring.datasource.url=jdbc:mysql://localhost:3306/todoapp?useSSL=false&serverTimezone=Asia/Seoul&characterEncoding=UTF-8
spring.datasource.username=todouser
spring.datasource.password=todopassword
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver

# HikariCP 커넥션 풀 설정
spring.datasource.hikari.maximum-pool-size=10
spring.datasource.hikari.minimum-idle=5
spring.datasource.hikari.connection-timeout=30000
spring.datasource.hikari.idle-timeout=600000
spring.datasource.hikari.max-lifetime=1800000

# JPA 설정
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=true
spring.jpa.properties.hibernate.format_sql=true
spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQL8Dialect
spring.jpa.properties.hibernate.default_batch_fetch_size=100
spring.jpa.open-in-view=false

# Redis 설정
spring.data.redis.host=localhost
spring.data.redis.port=6379
spring.data.redis.timeout=2000ms
spring.data.redis.lettuce.pool.max-active=10
spring.data.redis.lettuce.pool.max-idle=10
spring.data.redis.lettuce.pool.min-idle=1
spring.data.redis.lettuce.pool.time-between-eviction-runs=30s

# 캐시 설정
spring.cache.type=redis
spring.cache.redis.time-to-live=300000
spring.cache.redis.cache-null-values=false

# 로깅 설정
logging.level.com.yourpackage=DEBUG
logging.level.org.springframework.cache=DEBUG
logging.level.org.springframework.data.redis=DEBUG
logging.level.org.hibernate.SQL=DEBUG
logging.level.org.hibernate.type.descriptor.sql.BasicBinder=TRACE

# 커스텀 캐시 설정
cache.default-ttl=300
cache.todo-list-ttl=600
cache.todo-item-ttl=300

# 추가 성능 최적화 설정
spring.jpa.properties.hibernate.jdbc.batch_size=20
spring.jpa.properties.hibernate.order_inserts=true
spring.jpa.properties.hibernate.order_updates=true
spring.jpa.properties.hibernate.jdbc.batch_versioned_data=true
```

## 🔧 CacheConfig.java

```java
package com.yourpackage.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableCaching
public class CacheConfig {

    @Value("${cache.default-ttl:300}")
    private long defaultTtl;

    @Value("${cache.todo-list-ttl:600}")
    private long todoListTtl;

    @Value("${cache.todo-item-ttl:300}")
    private long todoItemTtl;

    @Bean
    public CacheManager cacheManager(RedisConnectionFactory redisConnectionFactory) {
        // 기본 캐시 설정
        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration
                .defaultCacheConfig()
                .serializeKeysWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new GenericJackson2JsonRedisSerializer()))
                .entryTtl(Duration.ofSeconds(defaultTtl))
                .disableCachingNullValues();

        // 캐시별 개별 설정
        Map<String, RedisCacheConfiguration> cacheConfigurations = new HashMap<>();
        
        // 전체 할 일 목록 캐시 (더 긴 TTL)
        cacheConfigurations.put("todos", defaultConfig
                .entryTtl(Duration.ofSeconds(todoListTtl)));
        
        // 개별 할 일 캐시
        cacheConfigurations.put("todo", defaultConfig
                .entryTtl(Duration.ofSeconds(todoItemTtl)));

        return RedisCacheManager.builder(redisConnectionFactory)
                .cacheDefaults(defaultConfig)
                .withInitialCacheConfigurations(cacheConfigurations)
                .build();
    }
}
```

## 🚀 실행 명령어

### 1. 컨테이너 실행
```bash
# 백그라운드에서 실행
docker-compose up -d

# 로그 확인
docker-compose logs -f

# 특정 서비스 로그만 확인
docker-compose logs -f mysql
docker-compose logs -f redis
```

### 2. 상태 확인
```bash
# 컨테이너 상태 확인
docker-compose ps

# MySQL 접속 테스트
docker exec -it todo-mysql mysql -u todouser -ptodopassword -e "SHOW DATABASES;"

# Redis 접속 테스트
docker exec -it todo-redis redis-cli ping
```

### 3. 정리
```bash
# 컨테이너 중지 및 제거
docker-compose down

# 볼륨까지 함께 제거 (데이터 완전 삭제)
docker-compose down -v
```

## 🔍 모니터링 도구

### Redis Insight
- URL: http://localhost:8001
- Redis 서버: `todo-redis:6379`
- 캐시 데이터 실시간 모니터링 가능

### MySQL 접속 정보
- Host: localhost
- Port: 3306
- Database: todoapp  
- Username: todouser
- Password: todopassword

## 📝 개발 팁

1. **초기 실행 시**
   ```bash
   # 1. Docker 컨테이너 실행
   docker-compose up -d
   
   # 2. 컨테이너 상태 확인 (healthy 상태까지 대기)
   docker-compose ps
   
   # 3. Spring Boot 애플리케이션 실행
   ./gradlew bootRun
   ```

2. **개발 중 캐시 확인**
   - Redis Insight에서 실시간 캐시 데이터 확인
   - Redis CLI: `docker exec -it todo-redis redis-cli`
   
3. **데이터 초기화**
   ```bash
   # MySQL 데이터만 초기화
   docker-compose restart mysql
   
   # Redis 캐시만 초기화  
   docker exec -it todo-redis redis-cli FLUSHALL
   ```