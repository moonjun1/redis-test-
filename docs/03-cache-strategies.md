# 3️⃣ 캐시 전략 상세 설명 - 언제, 어떻게 캐시할 것인가?

## 🎯 이번 장에서 배울 내용

✅ 캐시 전략의 종류와 특징  
✅ 언제 캐시를 사용해야 하는지  
✅ 캐시 키 설계 방법  
✅ TTL(만료시간) 설정 전략  
✅ 캐시 무효화 전략  
✅ 실제 코드 예제로 이해하기

## 🏗️ 캐시 전략 종류

### 1️⃣ Cache-Aside (Lazy Loading) 패턴 ⭐

**우리 프로젝트가 사용하는 방식**

```java
// 동작 방식:
@Cacheable(value = "todos", key = "'all'")
public List<Todo> getAllTodos() {
    // 1. 캐시 확인
    // 2. 있으면: 캐시에서 반환
    // 3. 없으면: DB 조회 → 캐시 저장 → 반환
    return todoRepository.findAll();
}
```

```
📊 장점:
✅ 필요할 때만 캐시 생성 (메모리 효율적)
✅ 캐시 실패해도 애플리케이션 정상 동작
✅ 구현이 간단함

📉 단점:
❌ 첫 번째 요청은 느림 (캐시 미스)
❌ 캐시와 DB 데이터 불일치 가능성
```

### 2️⃣ Write-Through 패턴

```java
// 데이터 저장 시 캐시도 함께 업데이트
@CachePut(value = "todo", key = "#todo.id")  // 항상 캐시 업데이트
public Todo saveTodo(Todo todo) {
    Todo saved = todoRepository.save(todo);
    // Spring이 자동으로 캐시에 저장
    return saved;
}
```

```
📊 장점:
✅ 캐시와 DB 데이터 일관성 보장
✅ 읽기 성능이 항상 빠름

📉 단점:
❌ 쓰기 성능 저하 (캐시 + DB 모두 업데이트)
❌ 사용하지 않는 데이터도 캐시에 저장
```

### 3️⃣ Write-Behind (Write-Back) 패턴

```java
// 캐시에만 먼저 저장, 나중에 DB에 반영
// 고성능이 필요한 경우 사용 (복잡함)
```

```
📊 장점:
✅ 쓰기 성능 매우 빠름
✅ DB 부하 감소

📉 단점:
❌ 구현 복잡함
❌ 캐시 서버 장애 시 데이터 손실 위험
❌ 데이터 일관성 보장 어려움
```

## 🎯 캐시 적용 기준 - 언제 캐시를 써야 할까?

### ✅ 캐시를 사용하면 좋은 경우

```java
// 1. 읽기가 쓰기보다 훨씬 많은 데이터
@Cacheable(value = "products", key = "#productId") 
public Product getProduct(Long productId) {
    // 상품 정보: 하루에 1000번 읽기, 1번 수정
    return productRepository.findById(productId);
}

// 2. 자주 조회되지만 변경이 적은 데이터  
@Cacheable(value = "categories", key = "'all'")
public List<Category> getCategories() {
    // 카테고리: 매일 수만 번 조회, 월 1회 변경
    return categoryRepository.findAll();
}

// 3. 계산 비용이 높은 데이터
@Cacheable(value = "statistics", key = "'daily'")  
public DailyStatistics getDailyStatistics() {
    // 복잡한 집계 쿼리: 실행에 5초 소요
    return calculateComplexStatistics();
}

// 4. 외부 API 호출 결과
@Cacheable(value = "weather", key = "#city", ttl = 1800) // 30분 캐시
public Weather getWeatherInfo(String city) {
    // 외부 날씨 API 호출: 응답 시간 불안정
    return weatherApiClient.getWeather(city);
}
```

### ❌ 캐시를 사용하지 말아야 하는 경우

```java
// 1. 실시간 정확성이 중요한 데이터
public BigDecimal getCurrentStockPrice(String symbol) {
    // 주식 가격: 캐시하면 안됨!
    return stockApi.getPrice(symbol);
}

// 2. 자주 변경되는 데이터
public List<Order> getPendingOrders() {
    // 주문 처리 중인 목록: 초 단위로 변경됨
    return orderRepository.findByStatusPending();
}

// 3. 사용자별로 다른 데이터
public List<RecommendedProduct> getPersonalRecommendations(Long userId) {
    // 개인화 추천: 사용자마다 다름, 메모리 낭비
    return recommendationService.getForUser(userId);
}

// 4. 대용량 데이터
public byte[] getLargeFile(Long fileId) {
    // 대용량 파일: 메모리 부족 위험
    return fileRepository.getFileContent(fileId);
}
```

## 🔑 캐시 키 설계 전략

### 1️⃣ 단순 키 (정적 키)

```java
// 전체 목록처럼 고정된 데이터
@Cacheable(value = "todos", key = "'all'")
public List<Todo> getAllTodos() { }

// Redis에 저장되는 키: "todos::all"
```

### 2️⃣ 매개변수 기반 키 (동적 키)

```java
// 단일 매개변수
@Cacheable(value = "todo", key = "#id")  
public Optional<Todo> getTodoById(Long id) { }
// Redis 키: "todo::123"

// 여러 매개변수 조합
@Cacheable(value = "todos", key = "#userId + '_' + #status")
public List<Todo> getTodosByUserAndStatus(Long userId, String status) { }
// Redis 키: "todos::1001_COMPLETED"

// 복잡한 키 생성
@Cacheable(value = "search", key = "#keyword + '_' + #page + '_' + #size")
public Page<Todo> searchTodos(String keyword, int page, int size) { }
// Redis 키: "search::redis_0_10"
```

### 3️⃣ 조건부 캐시

```java
// 특정 조건일 때만 캐시 적용
@Cacheable(value = "todo", key = "#id", condition = "#id > 0")
public Optional<Todo> getTodoById(Long id) { }

// 결과값 기준으로 캐시 여부 결정
@Cacheable(value = "search", key = "#keyword", unless = "#result.isEmpty()")
public List<Todo> searchTodos(String keyword) { }
```

### 4️⃣ 커스텀 키 생성기

```java
@Component
public class CustomKeyGenerator implements KeyGenerator {
    
    @Override
    public Object generate(Object target, Method method, Object... params) {
        StringBuilder sb = new StringBuilder();
        sb.append(target.getClass().getSimpleName());
        sb.append("_").append(method.getName());
        
        for (Object param : params) {
            sb.append("_").append(param.toString());
        }
        
        return sb.toString();
    }
}

// 사용법
@Cacheable(value = "custom", keyGenerator = "customKeyGenerator")
public List<Todo> complexSearch(String keyword, Date from, Date to) { }
```

## ⏰ TTL (Time To Live) 전략

### 1️⃣ 데이터 특성별 TTL 설정

```java
@Configuration
public class CacheConfig {
    
    // 자주 바뀌지 않는 데이터 → 긴 TTL
    @Bean
    public CacheManager cacheManager() {
        Map<String, RedisCacheConfiguration> configs = new HashMap<>();
        
        // 카테고리: 1일 (거의 안바뀜)
        configs.put("categories", defaultConfig()
            .entryTtl(Duration.ofDays(1)));
            
        // 상품 정보: 1시간 (가격 변동 고려)  
        configs.put("products", defaultConfig()
            .entryTtl(Duration.ofHours(1)));
            
        // 검색 결과: 10분 (적당한 신선도)
        configs.put("search", defaultConfig()
            .entryTtl(Duration.ofMinutes(10)));
            
        // 실시간성 중요: 1분 (최신 정보 보장)
        configs.put("notifications", defaultConfig()
            .entryTtl(Duration.ofMinutes(1)));
    }
}
```

### 2️⃣ 동적 TTL 설정

```java
// 어노테이션으로는 동적 TTL 설정이 어려우므로 직접 구현
@Service  
public class DynamicCacheService {
    
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    
    public List<Todo> getTodosWithDynamicTTL(String category) {
        String key = "todos:category:" + category;
        
        // 캐시 확인
        List<Todo> cached = (List<Todo>) redisTemplate.opsForValue().get(key);
        if (cached != null) {
            return cached;
        }
        
        // DB 조회
        List<Todo> todos = todoRepository.findByCategory(category);
        
        // 조건에 따라 다른 TTL 적용
        Duration ttl;
        if ("urgent".equals(category)) {
            ttl = Duration.ofMinutes(5);    // 긴급: 5분
        } else if ("work".equals(category)) {
            ttl = Duration.ofMinutes(30);   // 업무: 30분  
        } else {
            ttl = Duration.ofHours(2);      // 기타: 2시간
        }
        
        // 캐시 저장
        redisTemplate.opsForValue().set(key, todos, ttl);
        return todos;
    }
}
```

## 🗑️ 캐시 무효화 전략

### 1️⃣ 전체 무효화 (Evict All)

```java
// 새로운 할 일 추가 시 모든 목록 캐시 삭제
@CacheEvict(value = "todos", allEntries = true)
public Todo createTodo(String title) {
    Todo todo = todoRepository.save(new Todo(title));
    // 전체 목록이 바뀌었으므로 모든 캐시 삭제
    return todo;
}
```

### 2️⃣ 특정 키 무효화

```java
// 특정 할 일 수정 시 해당 캐시만 삭제
@CacheEvict(value = "todo", key = "#id")  
public Todo updateTodo(Long id, String newTitle) {
    Todo todo = todoRepository.findById(id).orElseThrow();
    todo.setTitle(newTitle);
    return todoRepository.save(todo);
    // 수정된 할 일의 캐시만 삭제
}
```

### 3️⃣ 다중 캐시 무효화

```java
// 여러 캐시를 한번에 무효화
@Caching(evict = {
    @CacheEvict(value = "todo", key = "#id"),           // 개별 캐시
    @CacheEvict(value = "todos", allEntries = true),    // 목록 캐시  
    @CacheEvict(value = "statistics", allEntries = true) // 통계 캐시
})
public void deleteTodo(Long id) {
    todoRepository.deleteById(id);
}
```

### 4️⃣ 조건부 무효화

```java
// 특정 조건일 때만 캐시 무효화
@CacheEvict(value = "todos", allEntries = true, condition = "#todo.important == true")
public Todo createTodo(Todo todo) {
    Todo saved = todoRepository.save(todo);
    // 중요한 할 일일 때만 캐시 무효화
    return saved;
}
```

## 📊 실제 프로젝트 캐시 전략 분석

### 우리 TodoService의 캐시 전략

```java
@Service
public class TodoService {
    
    // 📋 1. 전체 목록 - 자주 조회, 가끔 변경
    @Cacheable(value = "todos", key = "'all'")
    public List<Todo> getAllTodos() {
        // TTL: 10분 (목록은 상대적으로 안정적)
        return todoRepository.findAllOrderByCreatedAtDesc();
    }
    
    // 📄 2. 개별 조회 - 매우 자주 조회
    @Cacheable(value = "todo", key = "#id")  
    public Optional<Todo> getTodoById(Long id) {
        // TTL: 5분 (개별 항목은 더 자주 바뀔 수 있음)
        return todoRepository.findById(id);
    }
    
    // 📊 3. 상태별 목록 - 중간 정도 조회 빈도
    @Cacheable(value = "todos", key = "'completed'")
    public List<Todo> getCompletedTodos() {
        // 완료된 할 일은 잘 바뀌지 않음
        return todoRepository.findByCompletedTrue();
    }
    
    // ➕ 4. 생성 - 목록에 영향을 주므로 목록 캐시 무효화
    @CacheEvict(value = "todos", allEntries = true)
    public Todo createTodo(String title, String description) {
        // 새 항목이 추가되면 모든 목록 캐시가 무효해짐
        return todoRepository.save(new Todo(title, description));
    }
    
    // ✏️ 5. 수정 - 개별 + 목록 모두 무효화  
    @CacheEvict(value = {"todo", "todos"}, allEntries = true)
    public Optional<Todo> updateTodo(Long id, String title, String description, Boolean completed) {
        // 개별 항목과 목록 모두에 영향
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
    
    // 🗑️ 6. 삭제 - 개별 + 목록 모두 무효화
    @CacheEvict(value = {"todo", "todos"}, allEntries = true)  
    public boolean deleteTodo(Long id) {
        if (todoRepository.existsById(id)) {
            todoRepository.deleteById(id);
            return true;
        }
        return false;
    }
    
    // 🔍 7. 검색 - 캐시하지 않음 (결과가 다양함)
    public List<Todo> searchTodosByTitle(String keyword) {
        // 검색 결과는 키워드마다 다르고, 
        // 자주 호출되지 않으므로 캐시 안함
        return todoRepository.findByTitleContainingIgnoreCase(keyword);
    }
}
```

### 💡 전략 선택 이유

```java
// 1. 왜 전체 목록의 TTL이 더 길까?
@Cacheable(value = "todos", key = "'all'")  // 10분 TTL
vs
@Cacheable(value = "todo", key = "#id")     // 5분 TTL

이유:
- 전체 목록: 한 번 조회하면 여러 사용자가 공유
- 개별 항목: 특정 사용자만 관심, 더 자주 수정될 가능성

// 2. 왜 생성/수정/삭제 시 목록 캐시를 모두 지울까?
@CacheEvict(value = "todos", allEntries = true)

이유:
- 'all', 'completed', 'incomplete' 키가 모두 영향받음
- 어떤 키가 영향받을지 정확히 알기 어려움  
- 안전하게 모든 목록 캐시 삭제
```

## 🔥 고급 캐시 패턴

### 1️⃣ 캐시 워밍업 (Cache Warming)

```java
// 애플리케이션 시작 시 자주 사용되는 데이터 미리 캐싱
@Component
public class CacheWarmupService {
    
    @EventListener(ApplicationReadyEvent.class)
    public void warmupCache() {
        log.info("캐시 워밍업 시작");
        
        // 자주 조회되는 데이터들을 미리 로딩
        todoService.getAllTodos();           // 전체 목록 캐싱
        todoService.getCompletedTodos();     // 완료 목록 캐싱
        todoService.getIncompleteTodos();    // 미완료 목록 캐싱
        
        log.info("캐시 워밍업 완료");
    }
}
```

### 2️⃣ 캐시 재생성 (Cache Refresh)

```java
// 캐시가 만료되기 전에 미리 갱신
@Scheduled(fixedRate = 480000) // 8분마다 실행 (TTL 10분)
public void refreshCache() {
    log.info("캐시 미리 갱신 시작");
    
    // 기존 캐시 삭제 후 재생성
    cacheManager.getCache("todos").evict("all");
    todoService.getAllTodos(); // 새로 캐시 생성
    
    log.info("캐시 미리 갱신 완료");
}
```

### 3️⃣ 캐시 태그 (Cache Tags)

```java
// 관련된 여러 캐시를 그룹으로 관리
@Service
public class TaggedCacheService {
    
    // 사용자별로 태그를 붙여서 관리
    public void evictUserRelatedCaches(Long userId) {
        // 해당 사용자의 모든 관련 캐시 삭제
        cacheManager.getCache("user_todos").evict(userId);
        cacheManager.getCache("user_stats").evict(userId);  
        cacheManager.getCache("user_settings").evict(userId);
    }
}
```

## 📈 캐시 성능 최적화 팁

### 1️⃣ 적절한 캐시 크기 설정

```properties
# Redis 메모리 설정
spring.data.redis.jedis.pool.max-active=20      # 적절한 연결 풀 크기
spring.data.redis.timeout=1000ms                # 타임아웃은 짧게
```

### 2️⃣ 직렬화 최적화

```java
// JSON 대신 더 효율적인 직렬화 방식 사용 (고급 사용자용)
@Bean
public RedisTemplate<String, Object> redisTemplate() {
    RedisTemplate<String, Object> template = new RedisTemplate<>();
    
    // Kryo, FST 등 더 빠른 직렬화 사용 가능
    // 하지만 JSON이 디버깅에 더 유리함
    
    return template;
}
```

### 3️⃣ 캐시 히트율 모니터링

```java
// 캐시 성능을 지속적으로 모니터링
@Component
public class CacheMetrics {
    
    @Autowired
    private CacheManager cacheManager;
    
    @Scheduled(fixedRate = 60000) // 1분마다
    public void logCacheStats() {
        for (String cacheName : cacheManager.getCacheNames()) {
            Cache cache = cacheManager.getCache(cacheName);
            // 캐시 히트율, 사용량 등 로깅
            log.info("Cache {} - Hit Rate: {}%", cacheName, calculateHitRate(cache));
        }
    }
}
```

## ✅ 캐시 전략 체크리스트

### 📋 설계 시 확인사항
- [ ] 읽기:쓰기 비율이 적절한가? (3:1 이상 권장)
- [ ] 데이터 크기가 적절한가? (너무 크면 메모리 부족)
- [ ] 실시간성이 중요하지 않은가?
- [ ] 캐시 키가 중복되지 않는가?
- [ ] TTL이 적절하게 설정되었는가?

### 🔧 구현 시 확인사항  
- [ ] @EnableCaching이 적용되었는가?
- [ ] 캐시 무효화 로직이 올바른가?
- [ ] 조건부 캐싱이 필요하지 않은가?
- [ ] 에러 처리가 되어있는가?
- [ ] 로그가 적절히 남는가?

## 🎉 다음 단계

축하합니다! 캐시 전략을 마스터하셨네요.

**다음 문서**: [API 사용법 가이드](04-api-usage-guide.md)

### 📝 학습 체크리스트
- [ ] Cache-Aside 패턴을 이해했다
- [ ] 캐시를 써야 할 상황과 안 써야 할 상황을 안다
- [ ] 캐시 키 설계 원칙을 이해했다  
- [ ] TTL 설정 기준을 안다
- [ ] 캐시 무효화 전략을 이해했다
- [ ] 실제 프로젝트에 적용할 수 있다

모든 항목을 체크했다면 다음으로! 🚀