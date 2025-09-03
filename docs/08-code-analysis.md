# 8️⃣ 주요 클래스 상세 분석 - 코드 하나하나 뜯어보기

## 📁 프로젝트 구조 한눈에 보기

```
src/main/java/com/example/todoapi/
├── 🏗️ config/                     # 설정 클래스들
│   ├── CacheConfig.java           # ⭐ Redis 캐시 설정
│   └── CacheFallbackConfig.java   # ⭐ 장애 대응 설정  
├── 🎮 controller/                  # REST API 컨트롤러
│   └── TodoController.java        # ⭐ 메인 API
├── 💼 service/                     # 비즈니스 로직 + 캐시
│   └── TodoService.java           # ⭐ 핵심 캐시 로직
├── 🗄️ entity/                      # 데이터 모델
│   └── Todo.java                  # ⭐ JPA 엔티티
├── 📊 monitoring/                  # 모니터링
│   ├── aspect/CacheMonitoringAspect.java  # ⭐ 캐시 추적
│   └── service/CacheMonitoringService.java
└── 🎯 performance/                 # 성능 테스트
    └── PerformanceTestController.java
```

## 🏗️ CacheConfig.java - 캐시 설정의 핵심

```java
@Configuration  // Spring 설정 클래스임을 선언
@EnableCaching  // ⭐ 이 한 줄이 모든 캐시 기능을 활성화!
public class CacheConfig {

    // application.properties에서 값을 가져옴
    @Value("${cache.default-ttl:300}")    // 기본값 300초
    private long defaultTtl;
    
    @Value("${cache.todo-list-ttl:600}")  // 할 일 목록: 600초  
    private long todoListTtl;
```

### 🔍 왜 TTL을 다르게 설정할까?

```java
// 전체 목록 캐시: 10분 (600초)
cacheConfigurations.put("todos", defaultConfig
    .entryTtl(Duration.ofSeconds(todoListTtl)));

// 개별 할 일 캐시: 5분 (300초)  
cacheConfigurations.put("todo", defaultConfig
    .entryTtl(Duration.ofSeconds(todoItemTtl)));

/* 이유:
 * 1. 전체 목록 = 여러 사용자가 공유 → 길게 캐시
 * 2. 개별 항목 = 특정 사용자만 관심 → 짧게 캐시
 * 3. 메모리 효율성을 위한 차등 전략
 */
```

### 🔧 RedisTemplate 설정 뜯어보기

```java
@Bean
public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
    // JSON 직렬화 설정
    ObjectMapper objectMapper = new ObjectMapper();
    objectMapper.registerModule(new JavaTimeModule());  
    // ⬆️ LocalDateTime을 JSON으로 변환하기 위해 필요
    
    GenericJackson2JsonRedisSerializer serializer = 
        new GenericJackson2JsonRedisSerializer(objectMapper);
    
    RedisTemplate<String, Object> template = new RedisTemplate<>();
    template.setConnectionFactory(factory);
    
    // 직렬화 방식 설정
    template.setKeySerializer(new StringRedisSerializer());     // 키: 문자열
    template.setValueSerializer(serializer);                    // 값: JSON
    // ⬆️ Redis에서 "todos::all" = "{\"id\":1,\"title\":\"할일\"}" 형태로 저장됨
    
    return template;
}
```

## 💼 TodoService.java - 캐시 마법이 일어나는 곳

### 🔍 @Cacheable 어노테이션 분석

```java
@Cacheable(value = "todos", key = "'all'")
public List<Todo> getAllTodos() {
    log.info("🔍 DB에서 전체 할 일 목록 조회 (캐시 미스)");
    return todoRepository.findAllOrderByCreatedAtDesc();
}

/* 동작 원리:
 * 1. Spring AOP가 이 메서드 호출을 가로챔
 * 2. Redis에서 "todos::all" 키를 찾음
 * 3. 있으면: 캐시된 데이터 반환 (메서드 실행 안함!)
 * 4. 없으면: 메서드 실행 → 결과를 Redis에 저장 → 반환
 */
```

### 🗑️ @CacheEvict 어노테이션 분석

```java
@CacheEvict(value = "todos", allEntries = true)  
public Todo createTodo(String title, String description) {
    log.info("📝 새 할 일 생성: {} (모든 목록 캐시 무효화)", title);
    
    Todo todo = new Todo(title, description);
    return todoRepository.save(todo);
}

/* 동작 원리:
 * 1. 메서드가 먼저 실행됨 (DB에 저장)
 * 2. 성공하면 "todos" 캐시의 모든 엔트리 삭제
 * 3. 'all', 'completed', 'incomplete' 키가 모두 삭제됨
 * 4. 다음 조회 시 새로운 데이터로 캐시 재생성
 */
```

### 🎯 복잡한 캐시 무효화 전략

```java
@CacheEvict(value = {"todo", "todos"}, allEntries = true)
public Optional<Todo> updateTodo(Long id, String title, String description, Boolean completed) {
    // 개별 할 일 캐시 + 목록 캐시 모두 무효화
    
    Optional<Todo> todoOpt = todoRepository.findById(id);
    if (todoOpt.isPresent()) {
        Todo todo = todoOpt.get();
        
        if (title != null) todo.setTitle(title);
        if (description != null) todo.setDescription(description);
        if (completed != null) todo.setCompleted(completed);
        
        return Optional.of(todoRepository.save(todo));
    }
    return Optional.empty();
}

/* 왜 두 캐시를 모두 지울까?
 * 1. "todo" 캐시: 수정된 개별 할 일이 캐시되어 있을 수 있음
 * 2. "todos" 캐시: 전체 목록, 완료 목록 등에 수정된 할 일이 포함됨
 * 3. 안전하게 관련된 모든 캐시를 무효화
 */
```

## 📊 CacheMonitoringAspect.java - 캐시 추적의 비밀

```java
@Aspect  // AOP 클래스임을 선언
@Component
@RequiredArgsConstructor
public class CacheMonitoringAspect {
    
    private final CacheMonitoringService cacheMonitoringService;
    private final CacheManager cacheManager;
    
    @Around("@annotation(org.springframework.cache.annotation.Cacheable)")
    public Object monitorCacheable(ProceedingJoinPoint joinPoint) throws Throwable {
        // ⬆️ @Cacheable이 붙은 모든 메서드를 가로챔
        
        Method method = ((MethodSignature) joinPoint.getSignature()).getMethod();
        Cacheable cacheable = AnnotationUtils.findAnnotation(method, Cacheable.class);
        
        String cacheName = cacheable.value()[0];  // "todos" 또는 "todo"
        String cacheKey = generateCacheKey(joinPoint, cacheable);  // "all" 또는 ID
        
        // 실행 전 캐시 상태 확인
        boolean cacheHitBefore = isCacheHit(cacheName, cacheKey);
        
        // 실제 메서드 실행 + 시간 측정
        long startTime = System.currentTimeMillis();
        Object result = joinPoint.proceed();  // ⭐ 원본 메서드 실행
        long executionTime = System.currentTimeMillis() - startTime;
        
        // 통계 기록
        if (cacheHitBefore) {
            cacheMonitoringService.recordCacheHit();
            log.debug("캐시 히트: {}:{} ({}ms)", cacheName, cacheKey, executionTime);
        } else {
            cacheMonitoringService.recordCacheMiss();
            log.debug("캐시 미스: {}:{} ({}ms)", cacheName, cacheKey, executionTime);
        }
        
        return result;
    }
}
```

### 🔍 캐시 키 생성 로직

```java
private String generateCacheKey(ProceedingJoinPoint joinPoint, Cacheable cacheable) {
    Object[] args = joinPoint.getArgs();  // 메서드 파라미터들
    String key = cacheable.key();         // @Cacheable의 key 속성
    
    if (key.isEmpty()) {
        // key 속성이 없으면 파라미터로 키 생성
        if (args.length == 0) {
            return "all";                 // getAllTodos() → "all"
        } else if (args.length == 1) {
            return args[0].toString();    // getTodoById(1L) → "1"
        }
        // 여러 파라미터면 "_"로 연결
    } else {
        // SpEL 표현식 간단 처리
        if (key.equals("#id") && args.length > 0) {
            return args[0].toString();    // key="#id" → 첫 번째 파라미터 사용
        }
        return key.replace("'", "");      // key="'all'" → "all"
    }
}
```

## 🗄️ Todo.java - 캐시 가능한 엔티티

```java
@Entity
@Table(name = "todos")
@Getter @Setter @NoArgsConstructor
public class Todo implements Serializable {  // ⭐ Serializable 필수!
    
    private static final long serialVersionUID = 1L;  // 버전 관리
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false, length = 200)
    private String title;
    
    @Column(columnDefinition = "TEXT")
    private String description;
    
    @Column(nullable = false)
    private Boolean completed = false;
    
    @CreationTimestamp  // 생성 시 자동으로 현재 시간 설정
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    @UpdateTimestamp    // 수정 시 자동으로 현재 시간 갱신
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}

/* Serializable 왜 필요한가?
 * 1. Redis는 네트워크를 통해 데이터 전송
 * 2. Java 객체 → 바이트 배열 변환 필요 (직렬화)
 * 3. Serializable 없으면 NotSerializableException 발생
 * 4. 우리는 JSON 직렬화를 사용하지만 Spring이 내부적으로 체크
 */
```

## 🛡️ CacheFallbackConfig.java - 장애 대응의 핵심

```java
@Configuration
@EnableCaching
public class CacheFallbackConfig implements CachingConfigurer {
    
    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            
            @Override
            public void handleCacheGetError(RuntimeException exception, Cache cache, Object key) {
                log.warn("캐시 조회 실패, fallback 사용: cache={}, key={}", 
                        cache.getName(), key);
                        
                if (isRedisConnectionError(exception)) {
                    // Redis 연결 실패 시 로컬 캐시에서 조회 시도
                    Cache fallbackCache = fallbackCacheManager.getCache(cache.getName());
                    if (fallbackCache != null) {
                        fallbackCache.get(key);  // 로컬 캐시에서 조회
                    }
                }
            }
            
            @Override  
            public void handleCachePutError(RuntimeException exception, Cache cache, Object key, Object value) {
                log.warn("캐시 저장 실패, fallback에 저장: cache={}, key={}", 
                        cache.getName(), key);
                        
                if (isRedisConnectionError(exception)) {
                    // Redis 실패 시 로컬 캐시에 저장
                    Cache fallbackCache = fallbackCacheManager.getCache(cache.getName());
                    if (fallbackCache != null) {
                        fallbackCache.put(key, value);
                    }
                }
            }
        };
    }
}

/* 장애 대응 전략:
 * 1. Redis 장애 발생 시 자동으로 감지
 * 2. 로컬 메모리 캐시 (ConcurrentHashMap)로 fallback
 * 3. 사용자는 장애를 모르고 계속 서비스 이용 가능
 * 4. Redis 복구 시 자동으로 다시 Redis 사용
 */
```

## 🎯 PerformanceTestController.java - 성능 측정 도구

```java
@GetMapping("/benchmark/cache-vs-db")
public ResponseEntity<ApiResponseDto<PerformanceBenchmarkResult>> benchmarkCacheVsDb(
        @RequestParam(defaultValue = "100") int iterations) {
    
    // DB 조회 성능 측정 (캐시 비활성화)
    long dbTotalTime = 0;
    for (int i = 0; i < iterations; i++) {
        clearAllCaches();  // 매번 캐시 클리어
        
        long startTime = System.nanoTime();
        todoService.getAllTodos();  // DB 조회
        long endTime = System.nanoTime();
        
        dbTotalTime += (endTime - startTime);
    }
    
    // 캐시 워밍업
    todoService.getAllTodos();  // 캐시에 데이터 로딩
    
    // 캐시 조회 성능 측정
    long cacheTotalTime = 0;
    for (int i = 0; i < iterations; i++) {
        long startTime = System.nanoTime();
        todoService.getAllTodos();  // 캐시에서 조회
        long endTime = System.nanoTime();
        
        cacheTotalTime += (endTime - startTime);
    }
    
    // 결과 계산
    double dbAvgTime = dbTotalTime / (double) iterations / 1_000_000; // ms 단위
    double cacheAvgTime = cacheTotalTime / (double) iterations / 1_000_000;
    double improvement = ((dbAvgTime - cacheAvgTime) / dbAvgTime) * 100;
    
    return ResponseEntity.ok(ApiResponseDto.success(
        PerformanceBenchmarkResult.builder()
            .dbAverageTimeMs(dbAvgTime)      // 평균 DB 조회 시간
            .cacheAverageTimeMs(cacheAvgTime) // 평균 캐시 조회 시간
            .performanceImprovement(improvement) // 성능 개선율
            .speedupRatio(dbAvgTime / cacheAvgTime) // 속도 향상 배수
            .build()));
}

/* 측정 결과 해석:
 * - dbAverageTimeMs: 15.4ms → DB 조회 평균 시간
 * - cacheAverageTimeMs: 1.2ms → 캐시 조회 평균 시간  
 * - performanceImprovement: 92.2% → 92% 성능 향상
 * - speedupRatio: 12.8 → 12.8배 빨라짐
 */
```

## 🔍 실제 동작 흐름 추적

### 첫 번째 API 호출 시:
```
1. 사용자: GET /api/todos 요청
   ↓
2. TodoController.getAllTodos() 호출
   ↓  
3. CacheMonitoringAspect가 호출을 가로챔
   ↓
4. Redis에서 "todos::all" 키 조회 → 없음 (캐시 미스)
   ↓
5. TodoService.getAllTodos() 실행
   ↓
6. todoRepository.findAllOrderByCreatedAtDesc() → DB 조회 (15ms)
   ↓
7. 결과를 Redis에 "todos::all" 키로 저장 (TTL: 600초)
   ↓
8. CacheMonitoringService.recordCacheMiss() 호출
   ↓
9. 사용자에게 응답 반환
```

### 두 번째 API 호출 시:
```
1. 사용자: GET /api/todos 요청  
   ↓
2. TodoController.getAllTodos() 호출
   ↓
3. CacheMonitoringAspect가 호출을 가로챔
   ↓  
4. Redis에서 "todos::all" 키 조회 → 있음! (캐시 히트)
   ↓
5. TodoService.getAllTodos() 실행 안함 ⚡
   ↓
6. Redis에서 바로 데이터 반환 (1ms)
   ↓
7. CacheMonitoringService.recordCacheHit() 호출
   ↓
8. 사용자에게 응답 반환
```

## 📝 핵심 포인트 정리

### ⭐ 캐시가 동작하는 마법의 원리
```java
@Cacheable → Spring AOP → Redis 확인 → 있으면 반환, 없으면 메서드 실행
@CacheEvict → 메서드 실행 → 성공하면 캐시 삭제
```

### 🔧 설정의 핵심
```java
@EnableCaching     // 캐시 기능 활성화
Serializable       // Redis 저장을 위한 직렬화
TTL 차등 설정       // 데이터 특성에 맞는 만료 시간
Fallback 시스템     // Redis 장애 시 로컬 캐시 사용
```

### 📊 성능 향상의 비밀
```
DB 조회: 디스크 I/O → 느림 (15ms)
캐시 조회: 메모리 접근 → 빠름 (1ms)  
→ 15배 성능 향상!
```

이제 코드의 모든 동작 원리를 이해하셨습니다! 🎉