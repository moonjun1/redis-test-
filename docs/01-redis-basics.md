# 1️⃣ Redis 캐시 기본 개념 - 완전 초보자 가이드

## 🤔 Redis가 뭔가요?

**Redis**는 "Remote Dictionary Server"의 줄임말로, **메모리 기반의 고성능 데이터 저장소**입니다.

### 🍕 피자 가게 비유로 이해하기

Redis를 이해하기 위해 피자 가게 상황을 상상해보세요:

```
🏪 피자 가게 상황:
주방(DB) ──────── 카운터(Cache) ──────── 손님(사용자)
  느림               빠름                요청
 (3-5분)            (10초)
```

- **주방 = 데이터베이스(DB)**: 피자를 새로 만드는 곳 (느리지만 정확)
- **카운터 = Redis 캐시**: 인기있는 피자를 미리 준비해둔 곳 (빠름)
- **손님 = 사용자**: 피자를 주문하는 사람

**캐시 히트**: 카운터에 원하는 피자가 있어서 바로 가져가는 경우 ⚡
**캐시 미스**: 카운터에 없어서 주방에서 새로 만들어야 하는 경우 🐌

## 🚀 왜 Redis를 사용할까요?

### ⚡ 1. 엄청난 속도
```
DB 조회:     100ms (0.1초)
Redis 조회:    1ms (0.001초)
→ 100배 빠름!
```

### 💰 2. 비용 절약
```
DB 서버: 비싼 CPU, 디스크 I/O 필요
Redis:   저렴한 메모리만 사용
→ 서버 비용 대폭 절감
```

### 👥 3. 더 많은 사용자 처리
```
DB만 사용:        1,000명 동시 접속
DB + Redis 사용:  10,000명 동시 접속
→ 10배 더 많은 사용자
```

## 🔍 실제 사용 사례들

### 📱 1. 소셜 미디어 (Instagram 타임라인)
```python
# 캐시 없이 (느림)
def get_timeline(user_id):
    # DB에서 친구들 게시물을 매번 조회 (500ms)
    posts = db.query(f"SELECT * FROM posts WHERE user_id IN (친구목록)")
    return posts

# 캐시 사용 (빠름)  
def get_timeline(user_id):
    # Redis에서 먼저 확인 (1ms)
    cached = redis.get(f"timeline:{user_id}")
    if cached:
        return cached  # 캐시 히트!
    
    # 캐시에 없으면 DB 조회 후 캐시 저장
    posts = db.query("SELECT * FROM posts...")
    redis.setex(f"timeline:{user_id}", 300, posts)  # 5분간 캐시
    return posts
```

### 🛒 2. 쇼핑몰 (상품 정보)
```python
# 자주 조회되는 상품은 캐시에 저장
def get_product(product_id):
    # 1. Redis에서 먼저 찾기
    product = redis.get(f"product:{product_id}")
    if product:
        return product  # 캐시에서 빠르게 반환
    
    # 2. DB에서 조회 후 캐시 저장
    product = db.get_product(product_id)
    redis.setex(f"product:{product_id}", 3600, product)  # 1시간 캐시
    return product
```

## 🧠 Redis의 핵심 개념들

### 1️⃣ 키-값 저장소
```bash
# Redis는 이렇게 데이터를 저장합니다
키(Key)           값(Value)
"user:1001"   →   "{'name': '홍길동', 'age': 25}"
"product:123" →   "{'title': '아이폰', 'price': 100}"
"session:abc" →   "{'user_id': 1001, 'login_time': '2024-01-01'}"
```

### 2️⃣ 메모리 기반 저장
```
💾 일반 DB (디스크):     HDD/SSD에 저장 → 느림
🧠 Redis (메모리):      RAM에 저장 → 초고속
```

### 3️⃣ TTL (Time To Live) - 자동 만료
```bash
# 5분 후 자동 삭제
SETEX "session:user123" 300 "로그인정보"

# 1시간 후 자동 삭제  
SETEX "cache:popular_products" 3600 "인기상품목록"
```

## 🔄 캐시 동작 패턴

### 📖 Cache-Aside 패턴 (우리 프로젝트 방식)
```
1. 애플리케이션이 데이터 요청
2. 캐시에 있는지 먼저 확인
3-a. 있으면: 캐시에서 반환 (캐시 히트)
3-b. 없으면: DB 조회 → 캐시 저장 → 반환 (캐시 미스)
```

### 실제 코드 예시:
```java
@Service
public class TodoService {
    
    @Cacheable(value = "todos", key = "'all'")  // 캐시 있으면 메서드 실행 안함
    public List<Todo> getAllTodos() {
        log.info("DB에서 조회합니다"); // 캐시 미스일 때만 출력
        return todoRepository.findAll();
    }
    
    @CacheEvict(value = "todos", allEntries = true)  // 캐시 삭제
    public Todo createTodo(String title) {
        log.info("새 할일 생성 - 캐시 무효화");
        return todoRepository.save(new Todo(title));
    }
}
```

## 📊 캐시 성능 지표

### 🎯 캐시 히트율 (Hit Rate)
```
히트율 = (캐시 히트 수 / 전체 요청 수) × 100%

예시:
- 전체 요청: 1000번
- 캐시 히트: 800번
- 히트율: 80%

📈 좋은 히트율: 70% 이상
📉 나쁜 히트율: 50% 미만
```

### ⏱️ 응답 시간 개선
```
캐시 사용 전:
- 평균 응답 시간: 200ms
- 초당 처리 가능 요청: 50개

캐시 사용 후:
- 평균 응답 시간: 20ms (10배 개선!)  
- 초당 처리 가능 요청: 500개 (10배 개선!)
```

## 🛠️ Redis 데이터 타입들

### 1. String (문자열)
```bash
# 단순 값 저장
SET user:name "홍길동"
GET user:name  # "홍길동"

# 숫자 증가/감소
SET counter 0
INCR counter   # counter = 1
INCR counter   # counter = 2
```

### 2. Hash (해시 - 객체 저장)
```bash
# 사용자 정보 저장
HSET user:1001 name "홍길동"
HSET user:1001 age 25
HSET user:1001 city "서울"

# 조회
HGET user:1001 name    # "홍길동"
HGETALL user:1001      # 전체 정보
```

### 3. List (리스트)
```bash
# 최근 활동 저장
LPUSH recent_activities "로그인"
LPUSH recent_activities "상품조회"  
LPUSH recent_activities "구매"

# 최근 5개 활동 조회
LRANGE recent_activities 0 4
```

## 🚦 Redis 사용 시 주의사항

### ⚠️ 1. 메모리 제한
```
Redis는 RAM을 사용하므로:
- 너무 많은 데이터 저장 시 메모리 부족
- 중요하지 않은 데이터는 TTL 설정 필수
```

### ⚠️ 2. 데이터 휘발성
```
서버 재시작 시:
- 메모리 데이터는 사라짐 (휘발성)
- 중요한 데이터는 DB에 원본 보관 필수
```

### ⚠️ 3. 캐시 불일치
```
문제 상황:
1. DB 데이터 변경
2. 캐시 업데이트 깜빡함
3. 사용자는 이전 데이터 확인

해결책:
- 데이터 변경 시 캐시 무효화 (@CacheEvict)
- 적절한 TTL 설정
```

## 🏗️ 우리 프로젝트에서 Redis 역할

### 할 일(Todo) 캐시 시나리오:
```
1. 사용자가 할 일 목록 요청
2. Redis에 캐시된 목록이 있는지 확인
3. 있으면: Redis에서 즉시 반환 (빠름!)
4. 없으면: MySQL 조회 → Redis 저장 → 반환
5. 다음 요청부터는 Redis에서 빠르게 처리
```

### 캐시 무효화 시나리오:
```
1. 사용자가 새 할 일 추가
2. MySQL에 저장
3. Redis 캐시 무효화 (이전 목록 삭제)
4. 다음 목록 조회 시 새로운 데이터로 캐시 재생성
```

## 🎉 다음 단계

축하합니다! Redis의 기본 개념을 이해하셨네요.

**다음 문서**: [Spring Boot Redis 설정 가이드](02-spring-boot-redis-setup.md)

### 📝 학습 체크리스트
- [ ] Redis가 메모리 기반 캐시라는 것을 이해했다
- [ ] 캐시 히트/미스 개념을 이해했다  
- [ ] TTL의 필요성을 이해했다
- [ ] Redis 사용의 장점을 3가지 이상 말할 수 있다
- [ ] 캐시 히트율의 중요성을 이해했다

모든 항목을 체크했다면 다음 단계로 진행하세요! 🚀