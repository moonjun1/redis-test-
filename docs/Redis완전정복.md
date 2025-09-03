# Redis 완전 정복 가이드 ⚡

> Redis의 모든 것 - 기초부터 실전까지

## 📋 목차
1. [Redis란 무엇인가?](#redis란-무엇인가)
2. [Redis 설치 및 설정](#redis-설치-및-설정)
3. [Redis 데이터 타입](#redis-데이터-타입)
4. [Redis 명령어 완전 가이드](#redis-명령어-완전-가이드)
5. [Spring Boot와 Redis 연동](#spring-boot와-redis-연동)
6. [캐싱 전략](#캐싱-전략)
7. [Redis 성능 최적화](#redis-성능-최적화)
8. [실전 활용 예제](#실전-활용-예제)
9. [트러블슈팅](#트러블슈팅)

---

## Redis란 무엇인가?

### 🎯 Redis 개념

**Redis** (REmote DIctionary Server)는 메모리 기반의 **키-값 저장소**입니다.

```
전통적인 데이터베이스 vs Redis

MySQL (디스크 기반):
요청 → 디스크 읽기 → 메모리 로딩 → 처리 → 응답
속도: ~200ms

Redis (메모리 기반):
요청 → 메모리에서 직접 처리 → 응답  
속도: ~1ms (200배 빠름!)
```

### ⚡ Redis의 특징

| 특징 | 설명 | 장점 |
|------|------|------|
| **In-Memory** | 모든 데이터를 RAM에 저장 | 초고속 읽기/쓰기 |
| **NoSQL** | 관계형 구조 없음 | 유연한 데이터 구조 |
| **Key-Value** | 키로 값에 접근 | 단순하고 빠른 조회 |
| **Data Types** | 다양한 자료구조 지원 | 복잡한 연산 가능 |
| **Persistence** | 디스크에 데이터 저장 가능 | 데이터 영속성 보장 |
| **Pub/Sub** | 메시지 브로커 기능 | 실시간 통신 지원 |

### 🔄 Redis 사용 사례

#### 1. 캐싱 (가장 일반적)
```java
// 느린 DB 쿼리 결과를 Redis에 저장
@Cacheable("users")
public User getUserById(Long id) {
    return userRepository.findById(id); // 첫 번째만 DB 조회
}
```

#### 2. 세션 저장소
```java
// 사용자 로그인 정보를 Redis에 저장
redis.set("session:user123", "{userId: 123, role: 'admin'}")
```

#### 3. 실시간 순위표
```java
// 게임 점수 저장 및 순위 조회
redis.zadd("leaderboard", 9500, "player1")
redis.zrevrange("leaderboard", 0, 9) // 상위 10명
```

#### 4. 분산 락
```java
// 동시 접근 제어
redis.setex("lock:payment:123", 10, "locked") // 10초간 잠금
```

---

## Redis 설치 및 설정

### 🐳 Docker로 Redis 설치 (권장)

#### 1. 기본 Redis 실행
```bash
# Redis 7.0 실행
docker run -d \
  --name my-redis \
  -p 6379:6379 \
  redis:7-alpine

# Redis 연결 테스트
docker exec -it my-redis redis-cli ping
# 응답: PONG
```

#### 2. 데이터 영속화와 함께 실행
```bash
docker run -d \
  --name redis-persistent \
  -p 6379:6379 \
  -v redis-data:/data \
  redis:7-alpine redis-server --appendonly yes
```

#### 3. Docker Compose로 실행 (현재 프로젝트)
```yaml
version: '3.8'
services:
  redis:
    image: redis:7-alpine
    container_name: todo-redis
    ports:
      - "6379:6379"
    volumes:
      - redis_data:/data
    command: redis-server --appendonly yes --maxmemory 256mb
```

### ⚙️ Redis 설정 파일 (redis.conf)

```bash
# 메모리 설정
maxmemory 256mb
maxmemory-policy allkeys-lru  # 메모리 부족 시 LRU로 삭제

# 영속성 설정
save 900 1    # 900초마다 1개 이상 변경 시 저장
save 300 10   # 300초마다 10개 이상 변경 시 저장
save 60 10000 # 60초마다 10000개 이상 변경 시 저장

# AOF 설정 (더 안전한 영속성)
appendonly yes
appendfilename "appendonly.aof"

# 네트워크 설정
bind 0.0.0.0  # 외부 접속 허용
port 6379     # 기본 포트

# 보안 설정
requirepass mypassword  # 비밀번호 설정
```

---

## Redis 데이터 타입

### 1. String (문자열) 🔤

가장 기본적인 데이터 타입으로 텍스트, 숫자, 바이너리 데이터 저장 가능

```bash
# 문자열 저장/조회
SET name "John Doe"
GET name  # "John Doe"

# 숫자 증감
SET counter 0
INCR counter    # 1
INCRBY counter 5  # 6
DECR counter    # 5

# 만료 시간 설정
SETEX session:123 3600 "user_data"  # 3600초 후 만료
TTL session:123  # 남은 시간 확인

# 다중 설정/조회
MSET key1 "value1" key2 "value2"
MGET key1 key2  # ["value1", "value2"]
```

**실전 예제 - 캐싱:**
```java
// Spring Boot에서 String 타입 활용
@Service
public class CacheService {
    
    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    
    public void cacheUserProfile(Long userId, String profileJson) {
        String key = "profile:" + userId;
        redisTemplate.opsForValue().set(key, profileJson, Duration.ofHours(1));
    }
    
    public String getUserProfile(Long userId) {
        String key = "profile:" + userId;
        return redisTemplate.opsForValue().get(key);
    }
}
```

### 2. Hash (해시) 📋

객체의 필드를 저장하기에 최적화된 구조

```bash
# 사용자 정보 저장
HSET user:123 name "John" age 30 email "john@example.com"
HGET user:123 name   # "John"
HGETALL user:123     # {name: "John", age: "30", email: "john@example.com"}

# 필드 존재 확인
HEXISTS user:123 phone  # 0 (false)

# 숫자 필드 증감
HINCRBY user:123 age 1  # 31

# 다중 필드 조회
HMGET user:123 name email  # ["John", "john@example.com"]
```

**실전 예제 - 사용자 세션:**
```java
@Service
public class SessionService {
    
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    
    public void createSession(String sessionId, User user) {
        String key = "session:" + sessionId;
        Map<String, Object> sessionData = new HashMap<>();
        sessionData.put("userId", user.getId());
        sessionData.put("username", user.getUsername());
        sessionData.put("role", user.getRole());
        sessionData.put("loginTime", System.currentTimeMillis());
        
        redisTemplate.opsForHash().putAll(key, sessionData);
        redisTemplate.expire(key, Duration.ofMinutes(30)); // 30분 만료
    }
    
    public Map<Object, Object> getSession(String sessionId) {
        String key = "session:" + sessionId;
        return redisTemplate.opsForHash().entries(key);
    }
}
```

### 3. List (리스트) 📝

순서가 있는 데이터 집합, 큐나 스택으로 활용 가능

```bash
# 리스트 조작
LPUSH queue "task1"      # 왼쪽(앞)에 추가
RPUSH queue "task2"      # 오른쪽(뒤)에 추가
LPOP queue               # 왼쪽에서 제거하며 반환
RPOP queue               # 오른쪽에서 제거하며 반환

# 범위 조회
LRANGE queue 0 -1        # 전체 조회
LRANGE queue 0 2         # 처음 3개 조회

# 길이 확인
LLEN queue

# 블로킹 팝 (데이터가 들어올 때까지 대기)
BLPOP queue 10           # 10초 대기
```

**실전 예제 - 작업 큐:**
```java
@Service
public class TaskQueueService {
    
    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    
    // 작업 추가
    public void addTask(String taskData) {
        redisTemplate.opsForList().leftPush("task_queue", taskData);
    }
    
    // 작업 처리 (FIFO)
    public String processTask() {
        return redisTemplate.opsForList().rightPop("task_queue");
    }
    
    // 우선순위 작업 추가
    public void addPriorityTask(String taskData) {
        redisTemplate.opsForList().rightPush("priority_queue", taskData);
    }
    
    // 대기 중인 작업 개수
    public Long getQueueSize() {
        return redisTemplate.opsForList().size("task_queue");
    }
}
```

### 4. Set (집합) 🎯

중복되지 않는 데이터 집합

```bash
# 집합 조작
SADD tags "redis" "cache" "nosql"    # 집합에 추가
SMEMBERS tags                        # 모든 요소 조회
SISMEMBER tags "redis"               # 요소 존재 확인 (1)

# 집합 연산
SADD set1 "a" "b" "c"
SADD set2 "b" "c" "d"
SINTER set1 set2                     # 교집합: ["b", "c"]
SUNION set1 set2                     # 합집합: ["a", "b", "c", "d"]
SDIFF set1 set2                      # 차집합: ["a"]

# 랜덤 요소
SRANDMEMBER tags                     # 랜덤 요소 반환
SPOP tags                           # 랜덤 요소 제거하며 반환
```

**실전 예제 - 태그 시스템:**
```java
@Service
public class TagService {
    
    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    
    // 게시물에 태그 추가
    public void addTagsToPost(Long postId, Set<String> tags) {
        String key = "post:" + postId + ":tags";
        redisTemplate.opsForSet().add(key, tags.toArray(new String[0]));
    }
    
    // 공통 태그를 가진 게시물 찾기
    public Set<String> findCommonTags(Long postId1, Long postId2) {
        String key1 = "post:" + postId1 + ":tags";
        String key2 = "post:" + postId2 + ":tags";
        return redisTemplate.opsForSet().intersect(key1, key2);
    }
    
    // 인기 태그 (여러 게시물의 태그 합집합)
    public Set<String> getPopularTags(List<Long> postIds) {
        List<String> keys = postIds.stream()
            .map(id -> "post:" + id + ":tags")
            .collect(Collectors.toList());
        return redisTemplate.opsForSet().union(keys.get(0), 
            keys.subList(1, keys.size()).toArray(new String[0]));
    }
}
```

### 5. Sorted Set (정렬된 집합) 🏆

점수(score)로 정렬되는 집합, 순위표에 최적

```bash
# 점수와 함께 추가
ZADD leaderboard 100 "player1"
ZADD leaderboard 85 "player2"
ZADD leaderboard 120 "player3"

# 순위별 조회 (오름차순)
ZRANGE leaderboard 0 -1              # 전체
ZRANGE leaderboard 0 -1 WITHSCORES   # 점수 포함

# 역순 조회 (내림차순 - 순위표)
ZREVRANGE leaderboard 0 2            # 상위 3명
ZREVRANGE leaderboard 0 2 WITHSCORES

# 점수로 범위 조회
ZRANGEBYSCORE leaderboard 80 100     # 80~100점

# 순위 확인
ZREVRANK leaderboard "player1"       # player1의 순위

# 점수 증가
ZINCRBY leaderboard 10 "player1"     # player1에게 10점 추가
```

**실전 예제 - 실시간 순위표:**
```java
@Service
public class LeaderboardService {
    
    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    
    // 점수 업데이트
    public void updateScore(String gameId, String playerId, double score) {
        String key = "leaderboard:" + gameId;
        redisTemplate.opsForZSet().add(key, playerId, score);
    }
    
    // 상위 N명 조회
    public Set<ZSetOperations.TypedTuple<String>> getTopPlayers(String gameId, int count) {
        String key = "leaderboard:" + gameId;
        return redisTemplate.opsForZSet().reverseRangeWithScores(key, 0, count - 1);
    }
    
    // 플레이어 순위 조회
    public Long getPlayerRank(String gameId, String playerId) {
        String key = "leaderboard:" + gameId;
        return redisTemplate.opsForZSet().reverseRank(key, playerId);
    }
    
    // 점수 구간별 플레이어 수
    public Long countPlayersByScore(String gameId, double minScore, double maxScore) {
        String key = "leaderboard:" + gameId;
        return redisTemplate.opsForZSet().count(key, minScore, maxScore);
    }
}
```

---

## Redis 명령어 완전 가이드

### 🔧 기본 명령어

#### 연결 및 상태 확인
```bash
# Redis 서버 연결 테스트
PING                 # PONG 응답

# 서버 정보 조회
INFO                 # 전체 정보
INFO memory          # 메모리 정보만
INFO stats           # 통계 정보만

# 데이터베이스 선택 (0~15번)
SELECT 1             # 1번 DB 선택

# 현재 DB의 키 개수
DBSIZE

# 모든 키 조회 (주의: 운영 환경에서 사용 금지)
KEYS *               # 모든 키
KEYS user:*          # user: 로 시작하는 키

# 안전한 키 스캔 (운영 환경 권장)
SCAN 0               # 커서 기반 스캔
SCAN 0 MATCH user:* COUNT 10
```

#### 키 관리
```bash
# 키 존재 확인
EXISTS mykey         # 1 (존재), 0 (없음)

# 키 삭제
DEL key1 key2        # 여러 키 한번에 삭제
UNLINK key1          # 비동기 삭제 (큰 데이터에 적합)

# 키 만료 시간 설정
EXPIRE mykey 60      # 60초 후 만료
EXPIREAT mykey 1609459200  # 특정 시간에 만료

# 만료 시간 확인
TTL mykey            # 남은 시간 (초)
PTTL mykey           # 남은 시간 (밀리초)

# 만료 시간 제거
PERSIST mykey

# 키 이름 변경
RENAME oldkey newkey
```

### ⚡ 고급 명령어

#### 트랜잭션
```bash
# 트랜잭션 시작
MULTI
SET key1 "value1"
SET key2 "value2"
EXEC                 # 모든 명령어 실행

# 트랜잭션 취소
MULTI
SET key1 "value1"
DISCARD             # 트랜잭션 취소
```

#### 조건부 실행
```bash
# 키가 존재하지 않을 때만 설정
SET mykey "value" NX

# 키가 존재할 때만 설정  
SET mykey "value" XX

# 키 감시 (낙관적 락)
WATCH mykey
MULTI
SET mykey "new_value"
EXEC                # mykey가 변경되었다면 실행 안됨
```

#### Lua 스크립팅
```bash
# Lua 스크립트 실행
EVAL "return redis.call('get', 'mykey')" 0

# 복잡한 예제: 조회수 증가 + 로그
EVAL "
local count = redis.call('incr', KEYS[1])
redis.call('lpush', KEYS[2], ARGV[1] .. ':' .. count)
return count
" 2 views:page1 log:page1 "user123"
```

### 📊 모니터링 명령어

```bash
# 실시간 명령어 모니터링
MONITOR

# 메모리 사용량 분석
MEMORY USAGE mykey   # 특정 키의 메모리 사용량
MEMORY STATS         # 메모리 통계

# 느린 쿼리 로그
SLOWLOG GET 10       # 최근 10개 느린 명령어

# 클라이언트 정보
CLIENT LIST          # 연결된 클라이언트 목록
CLIENT INFO          # 현재 클라이언트 정보
```

---

## Spring Boot와 Redis 연동

### 🔧 의존성 설정

```gradle
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-data-redis'
    implementation 'org.springframework.boot:spring-boot-starter-cache'
    
    // Redis 커넥션 풀 (선택사항)
    implementation 'org.apache.commons:commons-pool2'
}
```

### ⚙️ Redis 설정 클래스

```java
@Configuration
@EnableCaching
public class RedisConfig {

    @Bean
    public RedisConnectionFactory redisConnectionFactory() {
        LettuceConnectionFactory factory = new LettuceConnectionFactory(
            new RedisStandaloneConfiguration("localhost", 6379)
        );
        
        // 커넥션 풀 설정
        LettucePoolingClientConfiguration poolConfig = 
            LettucePoolingClientConfiguration.builder()
                .poolConfig(GenericObjectPoolConfig.builder()
                    .maxTotal(10)
                    .maxIdle(10)
                    .minIdle(1)
                    .build())
                .build();
        factory.setClientConfiguration(poolConfig);
        
        return factory;
    }

    @Bean
    public RedisTemplate<String, Object> redisTemplate() {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(redisConnectionFactory());
        
        // 직렬화 설정
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(new GenericJackson2JsonRedisSerializer());
        template.setHashKeySerializer(new StringRedisSerializer());
        template.setHashValueSerializer(new GenericJackson2JsonRedisSerializer());
        
        template.afterPropertiesSet();
        return template;
    }

    @Bean
    public CacheManager cacheManager() {
        RedisCacheConfiguration config = RedisCacheConfiguration
            .defaultCacheConfig()
            .entryTtl(Duration.ofMinutes(10))
            .serializeKeysWith(RedisSerializationContext.SerializationPair
                .fromSerializer(new StringRedisSerializer()))
            .serializeValuesWith(RedisSerializationContext.SerializationPair
                .fromSerializer(new GenericJackson2JsonRedisSerializer()));

        return RedisCacheManager.builder(redisConnectionFactory())
            .cacheDefaults(config)
            .build();
    }
}
```

### 📝 RedisTemplate 사용법

```java
@Service
public class RedisService {
    
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    
    // String 연산
    public void setString(String key, String value, long timeout, TimeUnit unit) {
        redisTemplate.opsForValue().set(key, value, timeout, unit);
    }
    
    public String getString(String key) {
        return (String) redisTemplate.opsForValue().get(key);
    }
    
    // Hash 연산
    public void setHash(String key, String field, Object value) {
        redisTemplate.opsForHash().put(key, field, value);
    }
    
    public Object getHash(String key, String field) {
        return redisTemplate.opsForHash().get(key, field);
    }
    
    // List 연산
    public void pushToList(String key, Object value) {
        redisTemplate.opsForList().leftPush(key, value);
    }
    
    public Object popFromList(String key) {
        return redisTemplate.opsForList().rightPop(key);
    }
    
    // Set 연산
    public void addToSet(String key, Object... values) {
        redisTemplate.opsForSet().add(key, values);
    }
    
    public Set<Object> getSetMembers(String key) {
        return redisTemplate.opsForSet().members(key);
    }
    
    // Sorted Set 연산
    public void addToSortedSet(String key, Object value, double score) {
        redisTemplate.opsForZSet().add(key, value, score);
    }
    
    public Set<Object> getSortedSetRange(String key, long start, long end) {
        return redisTemplate.opsForZSet().reverseRange(key, start, end);
    }
    
    // 키 관리
    public boolean hasKey(String key) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(key));
    }
    
    public boolean deleteKey(String key) {
        return Boolean.TRUE.equals(redisTemplate.delete(key));
    }
    
    public boolean setExpire(String key, long timeout, TimeUnit unit) {
        return Boolean.TRUE.equals(redisTemplate.expire(key, timeout, unit));
    }
}
```

### 🏷️ Spring Cache 어노테이션

```java
@Service
public class UserService {
    
    // 메서드 결과를 캐시에 저장
    @Cacheable(value = "users", key = "#id")
    public User findById(Long id) {
        // 첫 번째 호출: DB 조회 후 캐시 저장
        // 이후 호출: 캐시에서 바로 반환
        return userRepository.findById(id);
    }
    
    // 조건부 캐싱
    @Cacheable(value = "users", key = "#id", condition = "#id > 0")
    public User findByIdConditional(Long id) {
        return userRepository.findById(id);
    }
    
    // 캐시 무효화
    @CacheEvict(value = "users", key = "#user.id")
    public User updateUser(User user) {
        return userRepository.save(user);
    }
    
    // 모든 캐시 무효화
    @CacheEvict(value = "users", allEntries = true)
    public void clearAllUsers() {
        // 구현부
    }
    
    // 캐시 업데이트
    @CachePut(value = "users", key = "#result.id")
    public User saveUser(User user) {
        return userRepository.save(user);
    }
    
    // 복합 어노테이션
    @Caching(
        cacheable = @Cacheable(value = "users", key = "#id"),
        evict = @CacheEvict(value = "user-stats", allEntries = true)
    )
    public User findAndInvalidateStats(Long id) {
        return userRepository.findById(id);
    }
}
```

---

## 캐싱 전략

### 💡 캐시 패턴

#### 1. Cache-Aside (Lazy Loading)
```java
@Service
public class ProductService {
    
    @Autowired
    private ProductRepository productRepository;
    
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    
    public Product getProduct(Long productId) {
        String cacheKey = "product:" + productId;
        
        // 1. 캐시에서 조회 시도
        Product cached = (Product) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached; // 캐시 히트
        }
        
        // 2. 캐시 미스 - DB에서 조회
        Product product = productRepository.findById(productId);
        
        // 3. 캐시에 저장
        if (product != null) {
            redisTemplate.opsForValue().set(cacheKey, product, 
                Duration.ofMinutes(30));
        }
        
        return product;
    }
}
```

#### 2. Write-Through
```java
@Service
public class ProductService {
    
    public Product updateProduct(Product product) {
        // 1. DB 업데이트
        Product saved = productRepository.save(product);
        
        // 2. 캐시도 동시 업데이트
        String cacheKey = "product:" + saved.getId();
        redisTemplate.opsForValue().set(cacheKey, saved, Duration.ofMinutes(30));
        
        return saved;
    }
}
```

#### 3. Write-Behind (Write-Back)
```java
@Service
public class ProductService {
    
    public Product updateProduct(Product product) {
        // 1. 캐시만 업데이트 (빠른 응답)
        String cacheKey = "product:" + product.getId();
        redisTemplate.opsForValue().set(cacheKey, product, Duration.ofMinutes(30));
        
        // 2. DB 업데이트는 비동기로 처리
        asyncService.updateProductAsync(product);
        
        return product;
    }
}
```

### 🎯 캐시 무효화 전략

#### 1. TTL 기반
```java
// 시간 기반 만료
@Cacheable(value = "products", key = "#id")
public Product getProduct(Long id) {
    return productRepository.findById(id);
}

@Configuration
public class CacheConfig {
    @Bean
    public CacheManager cacheManager() {
        return RedisCacheManager.builder(redisConnectionFactory())
            .cacheDefaults(RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(30))) // 30분 TTL
            .build();
    }
}
```

#### 2. 이벤트 기반 무효화
```java
@Service
public class ProductService {
    
    @CacheEvict(value = "products", key = "#product.id")
    public Product updateProduct(Product product) {
        Product saved = productRepository.save(product);
        
        // 관련 캐시도 무효화
        evictRelatedCaches(saved);
        
        return saved;
    }
    
    private void evictRelatedCaches(Product product) {
        // 카테고리별 상품 목록 캐시 무효화
        cacheManager.getCache("productsByCategory")
            .evict(product.getCategoryId());
        
        // 상품 통계 캐시 무효화
        cacheManager.getCache("productStats").clear();
    }
}
```

### 🔥 캐시 워밍 전략

```java
@Component
public class CacheWarmer {
    
    @Autowired
    private ProductService productService;
    
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    
    // 애플리케이션 시작 시 인기 상품 미리 캐싱
    @PostConstruct
    public void warmUpCache() {
        List<Product> popularProducts = productService.getPopularProducts();
        
        for (Product product : popularProducts) {
            String cacheKey = "product:" + product.getId();
            redisTemplate.opsForValue().set(cacheKey, product, Duration.ofHours(1));
        }
    }
    
    // 주기적으로 캐시 갱신
    @Scheduled(fixedRate = 3600000) // 1시간마다
    public void refreshCache() {
        // 만료 예정인 캐시들을 미리 갱신
        Set<String> keys = redisTemplate.keys("product:*");
        for (String key : keys) {
            Long ttl = redisTemplate.getExpire(key);
            if (ttl != null && ttl < 300) { // 5분 미만 남은 경우
                Long productId = Long.parseLong(key.split(":")[1]);
                Product product = productService.getProductFromDb(productId);
                redisTemplate.opsForValue().set(key, product, Duration.ofHours(1));
            }
        }
    }
}
```

---

## Redis 성능 최적화

### ⚡ 메모리 최적화

#### 1. 적절한 데이터 타입 선택
```bash
# 잘못된 예: 단순 카운터에 Hash 사용
HSET counter:user:123 count 1
HGET counter:user:123 count

# 올바른 예: String 타입 사용
SET counter:user:123 1
GET counter:user:123
INCR counter:user:123
```

#### 2. 키 네이밍 최적화
```bash
# 비효율적: 긴 키 이름
SET "user:profile:detailed:information:123" "data"

# 효율적: 짧고 명확한 키 이름
SET "u:p:123" "data"

# 하지만 가독성도 고려해야 함
SET "user:123:profile" "data"  # 균형점
```

#### 3. 메모리 정책 설정
```bash
# redis.conf
maxmemory 2gb
maxmemory-policy allkeys-lru  # LRU로 키 삭제

# 메모리 정책 옵션:
# noeviction: 삭제 안함 (메모리 부족 시 에러)
# allkeys-lru: 모든 키 중 LRU로 삭제
# volatile-lru: 만료 시간 있는 키 중 LRU로 삭제
# allkeys-random: 모든 키 중 랜덤 삭제
# volatile-ttl: 만료 시간이 가장 짧은 키 삭제
```

### 🔧 연결 최적화

#### 1. 커넥션 풀 설정
```java
@Configuration
public class RedisConfig {
    
    @Bean
    public LettuceConnectionFactory redisConnectionFactory() {
        GenericObjectPoolConfig<StatefulRedisConnection<String, String>> poolConfig = 
            new GenericObjectPoolConfig<>();
        poolConfig.setMaxTotal(20);        // 최대 연결 수
        poolConfig.setMaxIdle(20);         // 최대 유휴 연결 수
        poolConfig.setMinIdle(5);          // 최소 유휴 연결 수
        poolConfig.setMaxWaitMillis(3000); // 연결 대기 시간
        
        LettucePoolingClientConfiguration clientConfig = 
            LettucePoolingClientConfiguration.builder()
                .poolConfig(poolConfig)
                .commandTimeout(Duration.ofSeconds(2))
                .build();
        
        LettuceConnectionFactory factory = new LettuceConnectionFactory(
            new RedisStandaloneConfiguration("localhost", 6379), clientConfig);
        
        return factory;
    }
}
```

#### 2. 파이프라인 사용
```java
@Service
public class BatchRedisService {
    
    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    
    // 개별 요청 (비효율적)
    public void saveUsersBad(List<User> users) {
        for (User user : users) {
            redisTemplate.opsForValue().set("user:" + user.getId(), user.getName());
        }
    }
    
    // 파이프라인 사용 (효율적)
    public void saveUsersGood(List<User> users) {
        redisTemplate.executePipelined((RedisCallback<Object>) connection -> {
            for (User user : users) {
                connection.set(
                    ("user:" + user.getId()).getBytes(),
                    user.getName().getBytes()
                );
            }
            return null;
        });
    }
}
```

### 📊 모니터링 및 디버깅

#### 1. Redis 모니터링 지표
```java
@Component
public class RedisMonitor {
    
    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    
    @Scheduled(fixedRate = 60000) // 1분마다
    public void collectMetrics() {
        RedisConnection connection = redisTemplate.getConnectionFactory().getConnection();
        Properties info = connection.info("memory");
        
        // 메모리 사용량
        String usedMemory = info.getProperty("used_memory");
        String maxMemory = info.getProperty("maxmemory");
        
        // 히트율 계산
        Properties stats = connection.info("stats");
        String keyspaceHits = stats.getProperty("keyspace_hits");
        String keyspaceMisses = stats.getProperty("keyspace_misses");
        
        double hitRate = Double.parseDouble(keyspaceHits) / 
            (Double.parseDouble(keyspaceHits) + Double.parseDouble(keyspaceMisses));
        
        // 로그 출력 또는 메트릭 수집 시스템에 전송
        System.out.printf("Memory: %s/%s, Hit Rate: %.2f%%\n", 
            usedMemory, maxMemory, hitRate * 100);
    }
}
```

#### 2. 느린 쿼리 모니터링
```java
@Component
public class SlowQueryMonitor {
    
    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    
    public void checkSlowQueries() {
        RedisConnection connection = redisTemplate.getConnectionFactory().getConnection();
        List<Object> slowLog = connection.slowLogGet(10); // 최근 10개
        
        for (Object entry : slowLog) {
            // 느린 쿼리 분석 및 로깅
            System.out.println("Slow query: " + entry);
        }
    }
}
```

---

## 실전 활용 예제

### 🎮 실시간 게임 순위표

```java
@Service
public class GameLeaderboardService {
    
    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    
    // 플레이어 점수 업데이트
    public void updatePlayerScore(String gameId, String playerId, int score) {
        String leaderboardKey = "game:" + gameId + ":leaderboard";
        redisTemplate.opsForZSet().add(leaderboardKey, playerId, score);
        
        // 실시간 순위 변동 알림
        Long newRank = redisTemplate.opsForZSet().reverseRank(leaderboardKey, playerId);
        notifyRankChange(gameId, playerId, newRank + 1);
    }
    
    // 상위 N명 조회
    public List<PlayerRank> getTopPlayers(String gameId, int count) {
        String leaderboardKey = "game:" + gameId + ":leaderboard";
        Set<ZSetOperations.TypedTuple<String>> results = 
            redisTemplate.opsForZSet().reverseRangeWithScores(leaderboardKey, 0, count - 1);
        
        List<PlayerRank> rankings = new ArrayList<>();
        int rank = 1;
        for (ZSetOperations.TypedTuple<String> result : results) {
            rankings.add(new PlayerRank(rank++, result.getValue(), 
                result.getScore().intValue()));
        }
        return rankings;
    }
    
    // 플레이어 주변 순위 조회
    public List<PlayerRank> getPlayersAroundRank(String gameId, String playerId, int range) {
        String leaderboardKey = "game:" + gameId + ":leaderboard";
        Long playerRank = redisTemplate.opsForZSet().reverseRank(leaderboardKey, playerId);
        
        if (playerRank == null) return Collections.emptyList();
        
        long start = Math.max(0, playerRank - range);
        long end = playerRank + range;
        
        Set<ZSetOperations.TypedTuple<String>> results = 
            redisTemplate.opsForZSet().reverseRangeWithScores(leaderboardKey, start, end);
        
        // 결과 변환...
        return convertToPlayerRanks(results, start);
    }
}
```

### 📱 실시간 채팅 시스템

```java
@Service
public class ChatService {
    
    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    
    // 메시지 저장 (최근 100개만 유지)
    public void saveMessage(String roomId, ChatMessage message) {
        String messagesKey = "chat:" + roomId + ":messages";
        String messageJson = convertToJson(message);
        
        // 리스트에 추가
        redisTemplate.opsForList().leftPush(messagesKey, messageJson);
        
        // 최근 100개만 유지
        redisTemplate.opsForList().trim(messagesKey, 0, 99);
        
        // 메시지 만료 시간 설정 (24시간)
        redisTemplate.expire(messagesKey, Duration.ofHours(24));
    }
    
    // 최근 메시지 조회
    public List<ChatMessage> getRecentMessages(String roomId, int count) {
        String messagesKey = "chat:" + roomId + ":messages";
        List<String> messageJsons = redisTemplate.opsForList().range(messagesKey, 0, count - 1);
        
        return messageJsons.stream()
            .map(this::convertFromJson)
            .collect(Collectors.toList());
    }
    
    // 온라인 사용자 관리
    public void userJoinRoom(String roomId, String userId) {
        String onlineUsersKey = "chat:" + roomId + ":online";
        redisTemplate.opsForSet().add(onlineUsersKey, userId);
        redisTemplate.expire(onlineUsersKey, Duration.ofHours(1));
        
        // 사용자별 하트비트 설정
        String heartbeatKey = "heartbeat:" + userId;
        redisTemplate.opsForValue().set(heartbeatKey, "online", Duration.ofMinutes(5));
    }
    
    // 온라인 사용자 수 조회
    public Long getOnlineUserCount(String roomId) {
        String onlineUsersKey = "chat:" + roomId + ":online";
        return redisTemplate.opsForSet().size(onlineUsersKey);
    }
}
```

### 🛒 장바구니 시스템

```java
@Service
public class ShoppingCartService {
    
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    
    // 상품을 장바구니에 추가
    public void addItemToCart(String userId, CartItem item) {
        String cartKey = "cart:" + userId;
        
        // Hash를 사용하여 상품별로 관리
        redisTemplate.opsForHash().put(cartKey, item.getProductId(), item);
        
        // 장바구니 만료 시간 설정 (7일)
        redisTemplate.expire(cartKey, Duration.ofDays(7));
    }
    
    // 장바구니 전체 조회
    public Map<Object, Object> getCart(String userId) {
        String cartKey = "cart:" + userId;
        return redisTemplate.opsForHash().entries(cartKey);
    }
    
    // 상품 수량 증가
    public void increaseItemQuantity(String userId, String productId, int quantity) {
        String cartKey = "cart:" + userId;
        CartItem item = (CartItem) redisTemplate.opsForHash().get(cartKey, productId);
        
        if (item != null) {
            item.setQuantity(item.getQuantity() + quantity);
            redisTemplate.opsForHash().put(cartKey, productId, item);
        }
    }
    
    // 장바구니 통계
    public CartStatistics getCartStatistics(String userId) {
        String cartKey = "cart:" + userId;
        Map<Object, Object> cartItems = redisTemplate.opsForHash().entries(cartKey);
        
        int totalItems = cartItems.size();
        double totalPrice = cartItems.values().stream()
            .mapToDouble(item -> ((CartItem) item).getTotalPrice())
            .sum();
        
        return new CartStatistics(totalItems, totalPrice);
    }
    
    // 장바구니 비우기
    public void clearCart(String userId) {
        String cartKey = "cart:" + userId;
        redisTemplate.delete(cartKey);
    }
}
```

### 🔐 분산 락 구현

```java
@Component
public class RedisDistributedLock {
    
    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    
    private static final String LOCK_PREFIX = "lock:";
    private static final int DEFAULT_EXPIRE_TIME = 30; // 30초
    
    // 락 획득
    public boolean acquireLock(String lockKey, String lockValue, int expireTime) {
        String key = LOCK_PREFIX + lockKey;
        
        // SET key value NX EX expireTime
        Boolean result = redisTemplate.opsForValue().setIfAbsent(
            key, lockValue, Duration.ofSeconds(expireTime)
        );
        
        return Boolean.TRUE.equals(result);
    }
    
    // 락 해제 (Lua 스크립트로 원자적 실행)
    public boolean releaseLock(String lockKey, String lockValue) {
        String key = LOCK_PREFIX + lockKey;
        
        String script = 
            "if redis.call('get', KEYS[1]) == ARGV[1] then " +
            "    return redis.call('del', KEYS[1]) " +
            "else " +
            "    return 0 " +
            "end";
        
        Long result = redisTemplate.execute(
            new DefaultRedisScript<>(script, Long.class),
            Collections.singletonList(key),
            lockValue
        );
        
        return Long.valueOf(1).equals(result);
    }
    
    // 락을 사용한 메서드 실행
    public <T> T executeWithLock(String lockKey, int expireTime, Supplier<T> task) {
        String lockValue = UUID.randomUUID().toString();
        
        if (acquireLock(lockKey, lockValue, expireTime)) {
            try {
                return task.get();
            } finally {
                releaseLock(lockKey, lockValue);
            }
        } else {
            throw new RuntimeException("Failed to acquire lock: " + lockKey);
        }
    }
}

// 사용 예제
@Service
public class PaymentService {
    
    @Autowired
    private RedisDistributedLock distributedLock;
    
    public void processPayment(String userId, double amount) {
        String lockKey = "payment:" + userId;
        
        distributedLock.executeWithLock(lockKey, 10, () -> {
            // 중복 결제 방지를 위한 결제 로직
            User user = getUserBalance(userId);
            if (user.getBalance() >= amount) {
                user.setBalance(user.getBalance() - amount);
                updateUserBalance(user);
                createPaymentRecord(userId, amount);
            } else {
                throw new InsufficientBalanceException();
            }
            return null;
        });
    }
}
```

---

## 트러블슈팅

### ❗ 자주 발생하는 문제들

#### 1. 메모리 부족 문제

**증상:**
```
OOM command not allowed when used memory > 'maxmemory'
```

**해결 방법:**
```bash
# 메모리 사용량 확인
INFO memory

# 메모리 정책 확인
CONFIG GET maxmemory-policy

# 메모리 정책 변경
CONFIG SET maxmemory-policy allkeys-lru

# 큰 키 찾기
MEMORY USAGE key_name

# 메모리 최적화
# 1. 불필요한 키 삭제
# 2. TTL 설정으로 자동 만료
# 3. 압축된 데이터 타입 사용
```

#### 2. 연결 시간 초과

**증상:**
```java
org.springframework.dao.QueryTimeoutException: Redis command timed out
```

**해결 방법:**
```java
@Configuration
public class RedisConfig {
    
    @Bean
    public LettuceConnectionFactory redisConnectionFactory() {
        LettuceClientConfiguration clientConfig = 
            LettuceClientConfiguration.builder()
                .commandTimeout(Duration.ofSeconds(10))  // 명령어 타임아웃
                .shutdownTimeout(Duration.ofMillis(100)) // 종료 타임아웃
                .build();
        
        return new LettuceConnectionFactory(
            new RedisStandaloneConfiguration("localhost", 6379), clientConfig);
    }
}
```

#### 3. 직렬화 오류

**증상:**
```java
com.fasterxml.jackson.databind.JsonMappingException: No suitable constructor found
```

**해결 방법:**
```java
// 1. 기본 생성자 추가
public class MyClass {
    private String name;
    
    public MyClass() {} // 기본 생성자 필요
    
    public MyClass(String name) {
        this.name = name;
    }
}

// 2. Jackson 설정 변경
@Bean
public RedisTemplate<String, Object> redisTemplate() {
    RedisTemplate<String, Object> template = new RedisTemplate<>();
    
    ObjectMapper objectMapper = new ObjectMapper();
    objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    objectMapper.setSerializationInclusion(JsonInclude.Include.NON_NULL);
    
    GenericJackson2JsonRedisSerializer serializer = 
        new GenericJackson2JsonRedisSerializer(objectMapper);
    
    template.setDefaultSerializer(serializer);
    return template;
}
```

#### 4. 캐시 스탬피드 문제

**증상:**
여러 스레드가 동시에 같은 데이터를 DB에서 조회

**해결 방법:**
```java
@Service
public class CacheService {
    
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    
    @Autowired
    private RedisDistributedLock distributedLock;
    
    public User getUserWithLock(Long userId) {
        String cacheKey = "user:" + userId;
        String lockKey = "lock:user:" + userId;
        
        // 1. 캐시에서 조회
        User cachedUser = (User) redisTemplate.opsForValue().get(cacheKey);
        if (cachedUser != null) {
            return cachedUser;
        }
        
        // 2. 락을 획득한 스레드만 DB 조회
        return distributedLock.executeWithLock(lockKey, 5, () -> {
            // 다시 한번 캐시 확인 (다른 스레드가 이미 캐시했을 수 있음)
            User user = (User) redisTemplate.opsForValue().get(cacheKey);
            if (user != null) {
                return user;
            }
            
            // DB에서 조회 후 캐시 저장
            user = userRepository.findById(userId);
            if (user != null) {
                redisTemplate.opsForValue().set(cacheKey, user, Duration.ofMinutes(30));
            }
            return user;
        });
    }
}
```

### 🔧 성능 최적화 체크리스트

#### Redis 서버 최적화
```bash
# 1. 메모리 사용량 모니터링
redis-cli info memory | grep used_memory_human

# 2. 히트율 확인
redis-cli info stats | grep keyspace

# 3. 느린 쿼리 모니터링
redis-cli slowlog get 10

# 4. 클라이언트 연결 확인
redis-cli info clients

# 5. 파편화 확인
redis-cli info memory | grep mem_fragmentation_ratio
```

#### 애플리케이션 최적화
```java
// 1. 적절한 TTL 설정
@Cacheable(value = "products", key = "#id")
public Product getProduct(Long id) {
    return productRepository.findById(id);
}

// 2. 배치 처리 사용
public void saveMultipleKeys(Map<String, Object> data) {
    redisTemplate.opsForValue().multiSet(data);
}

// 3. 파이프라인 사용
public void batchUpdate(List<String> keys) {
    redisTemplate.executePipelined((RedisCallback<Object>) connection -> {
        for (String key : keys) {
            connection.incr(key.getBytes());
        }
        return null;
    });
}

// 4. 연결 풀 최적화
@Bean
public LettuceConnectionFactory redisConnectionFactory() {
    GenericObjectPoolConfig<StatefulRedisConnection<String, String>> poolConfig = 
        new GenericObjectPoolConfig<>();
    poolConfig.setMaxTotal(50);
    poolConfig.setMaxIdle(50);
    poolConfig.setMinIdle(10);
    
    return new LettuceConnectionFactory(
        new RedisStandaloneConfiguration("localhost", 6379),
        LettucePoolingClientConfiguration.builder().poolConfig(poolConfig).build()
    );
}
```

---

## 🎯 마무리

Redis는 단순한 캐시 솔루션을 넘어서 **다양한 용도로 활용 가능한 강력한 도구**입니다:

- **캐싱**: 데이터베이스 부하 감소
- **세션 스토어**: 분산 환경에서 세션 공유
- **메시지 브로커**: Pub/Sub으로 실시간 통신
- **분산 락**: 동시성 제어
- **순위표**: 실시간 랭킹 시스템

**핵심 포인트:**
1. 🎯 **적절한 데이터 타입 선택**이 성능을 좌우함
2. ⚡ **TTL과 메모리 관리**가 안정성의 핵심
3. 🔧 **모니터링과 최적화**는 지속적으로 진행
4. 🚀 **Spring Boot 통합**으로 쉬운 개발 가능

이 가이드를 통해 Redis의 기초부터 고급 활용법까지 모든 것을 학습할 수 있습니다! 🎉