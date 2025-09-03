# 2️⃣ Spring Boot Redis 설정 가이드 - 처음부터 끝까지

## 🎯 이번 장에서 배울 내용

✅ Spring Boot에 Redis 의존성 추가하기  
✅ Redis 연결 설정하기  
✅ 캐시 어노테이션 활성화하기  
✅ 실제 코드에서 캐시 적용하기  
✅ 캐시 설정 최적화하기  

## 🚀 1단계: 프로젝트 설정

### 📦 의존성 추가 (build.gradle)

```gradle
dependencies {
    // Spring Boot 기본 의존성
    implementation 'org.springframework.boot:spring-boot-starter-web'
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
    
    // ⭐ Redis 캐시 관련 의존성
    implementation 'org.springframework.boot:spring-boot-starter-data-redis'
    implementation 'org.springframework.boot:spring-boot-starter-cache'
    
    // 기타 유용한 의존성  
    implementation 'org.springframework.boot:spring-boot-starter-validation'
    implementation 'org.springframework.boot:spring-boot-starter-aop'
    
    // 데이터베이스
    runtimeOnly 'com.mysql:mysql-connector-j'
    
    // 개발 도구
    developmentOnly 'org.springframework.boot:spring-boot-devtools'
    compileOnly 'org.projectlombok:lombok'
    annotationProcessor 'org.projectlombok:lombok'
}
```

### 🔍 각 의존성이 하는 일

```
🔹 spring-boot-starter-data-redis
  → Redis 연결, RedisTemplate, Repository 지원

🔹 spring-boot-starter-cache  
  → @Cacheable, @CacheEvict 어노테이션 지원
  
🔹 spring-boot-starter-aop
  → 캐시 어노테이션이 AOP로 동작하므로 필요
```

## ⚙️ 2단계: Redis 연결 설정

### 📄 application.properties 파일 설정

```properties
# 서버 포트
server.port=8080

# MySQL 데이터베이스 설정
spring.datasource.url=jdbc:mysql://localhost:3306/todoapp
spring.datasource.username=todouser  
spring.datasource.password=todopassword
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver

# ⭐ Redis 연결 설정
spring.data.redis.host=localhost
spring.data.redis.port=6379
spring.data.redis.timeout=2000ms

# Redis 커넥션 풀 설정
spring.data.redis.lettuce.pool.max-active=10    # 최대 연결 수
spring.data.redis.lettuce.pool.max-idle=10      # 최대 대기 연결 수
spring.data.redis.lettuce.pool.min-idle=1       # 최소 대기 연결 수
spring.data.redis.lettuce.pool.time-between-eviction-runs=30s

# ⭐ Spring Cache 설정
spring.cache.type=redis                          # 캐시 타입을 Redis로 설정
spring.cache.redis.time-to-live=300000          # 기본 TTL: 5분 (밀리초)
spring.cache.redis.cache-null-values=false      # null 값은 캐시하지 않음

# 로깅 설정 (디버그용)
logging.level.com.example.todoapi=DEBUG
logging.level.org.springframework.cache=DEBUG
logging.level.org.springframework.data.redis=DEBUG
```

### 🔧 설정 값 상세 설명

```yaml
# Redis 연결 설정
spring.data.redis:
  host: localhost        # Redis 서버 주소
  port: 6379            # Redis 서버 포트 (기본값)
  timeout: 2000ms       # 연결 타임아웃
  
# 커넥션 풀 설정 (성능 최적화)
lettuce.pool:
  max-active: 10        # 동시에 사용할 수 있는 최대 연결 수
  max-idle: 10         # 유지할 수 있는 최대 대기 연결 수  
  min-idle: 1          # 항상 유지하는 최소 연결 수
```

### 🧪 Redis 연결 테스트

연결이 제대로 되었는지 확인해보겠습니다:

```java
// src/main/java/com/example/todoapi/config/RedisConnectionTest.java
@Component
@Slf4j
public class RedisConnectionTest implements CommandLineRunner {
    
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    
    @Override
    public void run(String... args) {
        try {
            // Redis 연결 테스트
            redisTemplate.opsForValue().set("connection_test", "Hello Redis!");
            String result = (String) redisTemplate.opsForValue().get("connection_test");
            
            log.info("✅ Redis 연결 성공! 테스트 결과: {}", result);
            
            // 테스트 키 삭제
            redisTemplate.delete("connection_test");
            
        } catch (Exception e) {
            log.error("❌ Redis 연결 실패: {}", e.getMessage());
        }
    }
}
```

## 🎛️ 3단계: 캐시 설정 클래스 작성

### 📝 기본 캐시 설정

```java
// src/main/java/com/example/todoapi/config/CacheConfig.java
@Configuration
@EnableCaching  // ⭐ 캐시 기능 활성화
@Slf4j
public class CacheConfig {

    // 커스텀 설정값들
    @Value("${cache.default-ttl:300}")      // 기본 5분
    private long defaultTtl;
    
    @Value("${cache.todo-list-ttl:600}")    // 할 일 목록: 10분  
    private long todoListTtl;
    
    @Value("${cache.todo-item-ttl:300}")    // 개별 할 일: 5분
    private long todoItemTtl;

    @Bean("redisCacheManager")
    public CacheManager cacheManager(RedisConnectionFactory redisConnectionFactory) {
        log.info("Redis 캐시 매니저 설정 시작");
        
        // JSON 직렬화 설정
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());  // LocalDateTime 지원
        objectMapper.activateDefaultTyping(
            objectMapper.getPolymorphicTypeValidator(), 
            ObjectMapper.DefaultTyping.NON_FINAL, 
            JsonTypeInfo.As.PROPERTY
        );
        
        GenericJackson2JsonRedisSerializer serializer = 
            new GenericJackson2JsonRedisSerializer(objectMapper);
        
        // 기본 캐시 설정
        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration
                .defaultCacheConfig()
                .serializeKeysWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer()))        // 키는 문자열
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(serializer))                         // 값은 JSON
                .entryTtl(Duration.ofSeconds(defaultTtl))                   // 기본 TTL
                .disableCachingNullValues();                                // null 값 캐싱 안함

        // 캐시별 개별 설정
        Map<String, RedisCacheConfiguration> cacheConfigurations = new HashMap<>();
        
        // "todos" 캐시: 할 일 목록 (더 긴 TTL)
        cacheConfigurations.put("todos", defaultConfig
                .entryTtl(Duration.ofSeconds(todoListTtl)));
        
        // "todo" 캐시: 개별 할 일
        cacheConfigurations.put("todo", defaultConfig
                .entryTtl(Duration.ofSeconds(todoItemTtl)));

        log.info("캐시 설정 완료 - 기본TTL: {}초, 할일목록TTL: {}초, 개별할일TTL: {}초", 
                defaultTtl, todoListTtl, todoItemTtl);

        return RedisCacheManager.builder(redisConnectionFactory)
                .cacheDefaults(defaultConfig)                      // 기본 설정
                .withInitialCacheConfigurations(cacheConfigurations) // 개별 설정
                .build();
    }
    
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory redisConnectionFactory) {
        // JSON 직렬화 설정 (위와 동일)
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.activateDefaultTyping(objectMapper.getPolymorphicTypeValidator(), 
            ObjectMapper.DefaultTyping.NON_FINAL, JsonTypeInfo.As.PROPERTY);
        
        GenericJackson2JsonRedisSerializer serializer = 
            new GenericJackson2JsonRedisSerializer(objectMapper);
        
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(redisConnectionFactory);
        
        // 직렬화 설정
        template.setKeySerializer(new StringRedisSerializer());           // 키: 문자열
        template.setHashKeySerializer(new StringRedisSerializer());       // 해시 키: 문자열  
        template.setValueSerializer(serializer);                          // 값: JSON
        template.setHashValueSerializer(serializer);                      // 해시 값: JSON
        template.setDefaultSerializer(serializer);                        // 기본: JSON
        
        template.afterPropertiesSet();
        
        log.info("RedisTemplate 설정 완료");
        return template;
    }
}
```

### 🔍 설정 클래스 핵심 포인트

```java
@EnableCaching  // 이 어노테이션이 캐시 기능을 활성화합니다!

// TTL을 다르게 설정하는 이유:
cacheConfigurations.put("todos", defaultConfig
    .entryTtl(Duration.ofSeconds(600)));    // 목록은 10분 (자주 바뀌지 않음)
    
cacheConfigurations.put("todo", defaultConfig  
    .entryTtl(Duration.ofSeconds(300)));    // 개별 항목은 5분 (더 자주 갱신)
```

## 📦 4단계: 엔티티 클래스 작성

```java
// src/main/java/com/example/todoapi/entity/Todo.java
@Entity
@Table(name = "todos")
@Getter @Setter @NoArgsConstructor
public class Todo implements Serializable {  // ⭐ Serializable 구현 필수!
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false, length = 200)
    private String title;
    
    @Column(columnDefinition = "TEXT")
    private String description;
    
    @Column(nullable = false)
    private Boolean completed = false;
    
    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    @UpdateTimestamp  
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    // 생성자
    public Todo(String title, String description) {
        this.title = title;
        this.description = description;
        this.completed = false;
    }
    
    // 완료 처리 메서드
    public void markAsCompleted() {
        this.completed = true;
    }
}
```

### ⚠️ 중요: Serializable 인터페이스

```java
public class Todo implements Serializable {
    // Redis에 저장하려면 직렬화 가능해야 합니다!
}

// 이유:
// 1. Redis는 네트워크를 통해 데이터를 주고받음
// 2. Java 객체를 네트워크로 전송하려면 직렬화 필요
// 3. Serializable을 구현하지 않으면 캐시 저장 시 오류 발생
```

## 🛢️ 5단계: Repository 작성

```java  
// src/main/java/com/example/todoapi/repository/TodoRepository.java
@Repository
public interface TodoRepository extends JpaRepository<Todo, Long> {
    
    // 생성 시간 내림차순으로 전체 조회
    @Query("SELECT t FROM Todo t ORDER BY t.createdAt DESC")
    List<Todo> findAllOrderByCreatedAtDesc();
    
    // 완료 상태별 조회
    List<Todo> findByCompletedTrue();    // 완료된 할 일
    List<Todo> findByCompletedFalse();   // 미완료 할 일
    
    // 제목으로 검색 (대소문자 무시)
    List<Todo> findByTitleContainingIgnoreCase(String keyword);
    
    // 완료 상태별 개수 조회
    long countByCompleted(Boolean completed);
}
```

## 🎯 6단계: 서비스 클래스에 캐시 적용

```java
// src/main/java/com/example/todoapi/service/TodoService.java  
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)  // 기본적으로 읽기 전용
@Slf4j
public class TodoService {
    
    private final TodoRepository todoRepository;
    
    // ⭐ 전체 할 일 목록 조회 (캐시 적용)
    @Cacheable(value = "todos", key = "'all'")  
    public List<Todo> getAllTodos() {
        log.info("🔍 DB에서 전체 할 일 목록 조회 (캐시 미스)");
        return todoRepository.findAllOrderByCreatedAtDesc();
    }
    
    // ⭐ ID로 할 일 조회 (캐시 적용)
    @Cacheable(value = "todo", key = "#id")
    public Optional<Todo> getTodoById(Long id) {
        log.info("🔍 DB에서 할 일 조회 (캐시 미스): ID = {}", id);
        return todoRepository.findById(id);
    }
    
    // ⭐ 완료된 할 일 목록 (캐시 적용)
    @Cacheable(value = "todos", key = "'completed'")
    public List<Todo> getCompletedTodos() {
        log.info("🔍 DB에서 완료된 할 일 목록 조회 (캐시 미스)");
        return todoRepository.findByCompletedTrue();
    }
    
    // ⭐ 미완료 할 일 목록 (캐시 적용)  
    @Cacheable(value = "todos", key = "'incomplete'")
    public List<Todo> getIncompleteTodos() {
        log.info("🔍 DB에서 미완료 할 일 목록 조회 (캐시 미스)");
        return todoRepository.findByCompletedFalse();
    }
    
    // ⭐ 새 할 일 생성 (캐시 무효화)
    @Transactional
    @CacheEvict(value = "todos", allEntries = true)  // 모든 목록 캐시 삭제
    public Todo createTodo(String title, String description) {
        log.info("📝 새 할 일 생성: {} (모든 목록 캐시 무효화)", title);
        
        Todo todo = new Todo(title, description);
        return todoRepository.save(todo);
    }
    
    // ⭐ 할 일 수정 (캐시 무효화)
    @Transactional  
    @CacheEvict(value = {"todo", "todos"}, allEntries = true)  // 개별 + 목록 캐시 모두 삭제
    public Optional<Todo> updateTodo(Long id, String title, String description, Boolean completed) {
        log.info("✏️ 할 일 수정: ID = {} (모든 관련 캐시 무효화)", id);
        
        Optional<Todo> todoOptional = todoRepository.findById(id);
        if (todoOptional.isPresent()) {
            Todo todo = todoOptional.get();
            
            if (title != null) todo.setTitle(title);
            if (description != null) todo.setDescription(description);  
            if (completed != null) todo.setCompleted(completed);
            
            return Optional.of(todoRepository.save(todo));
        }
        
        return Optional.empty();
    }
    
    // ⭐ 할 일 삭제 (캐시 무효화)
    @Transactional
    @CacheEvict(value = {"todo", "todos"}, allEntries = true)
    public boolean deleteTodo(Long id) {
        log.info("🗑️ 할 일 삭제: ID = {} (모든 관련 캐시 무효화)", id);
        
        if (todoRepository.existsById(id)) {
            todoRepository.deleteById(id);
            return true;
        }
        return false;
    }
    
    // 검색은 캐시하지 않음 (매번 다른 결과가 나올 수 있음)
    public List<Todo> searchTodosByTitle(String keyword) {
        log.info("🔍 제목 검색: {}", keyword);
        return todoRepository.findByTitleContainingIgnoreCase(keyword);
    }
}
```

### 🔍 캐시 어노테이션 상세 설명

```java
// 1. @Cacheable - 조회 시 캐시 적용
@Cacheable(value = "todos", key = "'all'")
//         캐시명      키 이름

// 동작 방식:
// 1) Redis에서 "todos::all" 키로 데이터 조회
// 2) 있으면: 캐시된 데이터 반환 (메서드 실행 안함)  
// 3) 없으면: 메서드 실행 → 결과를 Redis에 저장 → 반환

// 2. @CacheEvict - 캐시 삭제
@CacheEvict(value = "todos", allEntries = true)
//          캐시명        모든 엔트리 삭제

// 동작 방식:
// 1) 메서드 실행
// 2) "todos" 캐시의 모든 데이터 삭제 
// 3) 다음 조회 시 새로운 데이터로 캐시 재생성
```

## 🌐 7단계: 컨트롤러 작성

```java
// src/main/java/com/example/todoapi/controller/TodoController.java
@RestController
@RequestMapping("/api/todos")
@RequiredArgsConstructor
@Slf4j
public class TodoController {
    
    private final TodoService todoService;
    
    // 전체 할 일 목록 조회
    @GetMapping
    public ResponseEntity<ApiResponseDto<List<TodoResponseDto>>> getAllTodos() {
        log.info("📋 전체 할 일 목록 조회 요청");
        
        List<Todo> todos = todoService.getAllTodos();
        List<TodoResponseDto> response = todos.stream()
                .map(TodoResponseDto::from)
                .toList();
        
        return ResponseEntity.ok(ApiResponseDto.success(response));
    }
    
    // ID로 할 일 조회
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponseDto<TodoResponseDto>> getTodoById(@PathVariable Long id) {
        log.info("📋 할 일 조회 요청: ID = {}", id);
        
        Optional<Todo> todo = todoService.getTodoById(id);
        if (todo.isPresent()) {
            return ResponseEntity.ok(ApiResponseDto.success(TodoResponseDto.from(todo.get())));
        }
        
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponseDto.error("할 일을 찾을 수 없습니다."));
    }
    
    // 새 할 일 생성
    @PostMapping  
    public ResponseEntity<ApiResponseDto<TodoResponseDto>> createTodo(
            @Valid @RequestBody TodoRequestDto request) {
        log.info("📝 새 할 일 생성 요청: {}", request.getTitle());
        
        Todo todo = todoService.createTodo(request.getTitle(), request.getDescription());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.success(TodoResponseDto.from(todo)));
    }
    
    // 할 일 수정
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponseDto<TodoResponseDto>> updateTodo(
            @PathVariable Long id,
            @Valid @RequestBody TodoRequestDto request) {
        log.info("✏️ 할 일 수정 요청: ID = {}", id);
        
        Optional<Todo> updated = todoService.updateTodo(
                id, 
                request.getTitle(), 
                request.getDescription(), 
                request.getCompleted()
        );
        
        if (updated.isPresent()) {
            return ResponseEntity.ok(ApiResponseDto.success(TodoResponseDto.from(updated.get())));
        }
        
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponseDto.error("할 일을 찾을 수 없습니다."));
    }
    
    // 할 일 삭제
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<String>> deleteTodo(@PathVariable Long id) {
        log.info("🗑️ 할 일 삭제 요청: ID = {}", id);
        
        boolean deleted = todoService.deleteTodo(id);
        if (deleted) {
            return ResponseEntity.ok(ApiResponseDto.success("할 일이 삭제되었습니다."));
        }
        
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponseDto.error("할 일을 찾을 수 없습니다."));
    }
}
```

## 🔧 8단계: 설정값 추가

application.properties에 캐시 관련 설정을 더 추가해보겠습니다:

```properties
# 커스텀 캐시 TTL 설정
cache.default-ttl=300          # 기본 5분
cache.todo-list-ttl=600        # 할 일 목록: 10분 (자주 바뀌지 않음)
cache.todo-item-ttl=300        # 개별 할 일: 5분

# Redis 메모리 최적화 설정
spring.data.redis.jedis.pool.max-wait=-1ms
spring.data.redis.jedis.pool.enabled=true
```

## 🧪 9단계: 동작 확인 테스트

### 1️⃣ 애플리케이션 실행
```bash  
# Docker로 Redis 실행
docker run -d -p 6379:6379 --name redis redis:7-alpine

# Spring Boot 애플리케이션 실행
./gradlew bootRun
```

### 2️⃣ 캐시 동작 테스트

```bash
# 1. 첫 번째 조회 (캐시 미스 - DB 조회)
curl http://localhost:8080/api/todos
# 로그: "🔍 DB에서 전체 할 일 목록 조회 (캐시 미스)"

# 2. 두 번째 조회 (캐시 히트 - Redis에서 조회)  
curl http://localhost:8080/api/todos  
# 로그가 출력되지 않음 (메서드 실행 안됨)

# 3. 새 할 일 생성 (캐시 무효화)
curl -X POST http://localhost:8080/api/todos \
  -H "Content-Type: application/json" \
  -d '{"title": "Redis 테스트", "description": "캐시 동작 확인"}'
# 로그: "📝 새 할 일 생성: Redis 테스트 (모든 목록 캐시 무효화)"

# 4. 다시 조회 (캐시 재생성)
curl http://localhost:8080/api/todos
# 로그: "🔍 DB에서 전체 할 일 목록 조회 (캐시 미스)"
```

### 3️⃣ Redis CLI로 캐시 확인

```bash
# Redis CLI 접속
docker exec -it redis redis-cli

# 캐시된 키 확인
127.0.0.1:6379> KEYS *
1) "todos::all"
2) "todo::1"

# 캐시된 데이터 확인  
127.0.0.1:6379> GET "todos::all"
# JSON 형태의 할 일 목록이 출력됨

# TTL 확인
127.0.0.1:6379> TTL "todos::all"
(integer) 567    # 남은 생존시간 (초)
```

## ✅ 설정 완료 체크리스트

- [ ] Redis 의존성 추가 완료
- [ ] application.properties Redis 설정 완료  
- [ ] CacheConfig 클래스 작성 완료
- [ ] @EnableCaching 어노테이션 추가 완료
- [ ] Entity에 Serializable 구현 완료
- [ ] Service에 캐시 어노테이션 적용 완료
- [ ] Redis 연결 테스트 성공
- [ ] 캐시 동작 확인 테스트 성공

## 🚨 자주 발생하는 오류 해결

### 1️⃣ Redis 연결 실패
```
오류: Unable to connect to Redis
해결: 
1) Docker Redis 컨테이너 실행 확인
2) 포트 6379가 열려있는지 확인  
3) application.properties 연결 정보 확인
```

### 2️⃣ 직렬화 오류
```
오류: NotSerializableException
해결: Entity 클래스에 Serializable 구현
public class Todo implements Serializable { }
```

### 3️⃣ 캐시가 적용되지 않음
```
원인: @EnableCaching 어노테이션 누락
해결: CacheConfig 클래스에 @EnableCaching 추가
```

## 🎉 다음 단계

축하합니다! Spring Boot Redis 설정을 완료했습니다.

**다음 문서**: [캐시 전략 상세 설명](03-cache-strategies.md)

### 📝 학습 체크리스트
- [ ] Redis 의존성의 역할을 이해했다
- [ ] CacheManager 설정 방법을 이해했다
- [ ] @Cacheable과 @CacheEvict의 차이를 안다
- [ ] TTL 설정의 중요성을 이해했다
- [ ] 캐시 키 전략을 이해했다

모든 항목을 체크했다면 다음 단계로! 🚀