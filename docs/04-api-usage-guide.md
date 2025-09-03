# 4️⃣ API 사용법 가이드 - 실제 사용 예제들

## 🎯 전체 API 목록

### 📋 할 일 관리 API
| 메서드 | URL | 설명 | 캐시 여부 |
|--------|-----|------|----------|
| GET | `/api/todos` | 전체 할 일 목록 조회 | ✅ 캐시 |
| GET | `/api/todos/{id}` | 특정 할 일 조회 | ✅ 캐시 |
| POST | `/api/todos` | 새 할 일 생성 | ❌ 캐시 무효화 |
| PUT | `/api/todos/{id}` | 할 일 수정 | ❌ 캐시 무효화 |
| DELETE | `/api/todos/{id}` | 할 일 삭제 | ❌ 캐시 무효화 |

### 📊 성능 테스트 API
| 메서드 | URL | 설명 |
|--------|-----|------|
| POST | `/api/performance/bulk-create?count=100` | 대량 데이터 생성 |
| GET | `/api/performance/benchmark/cache-vs-db` | 캐시 vs DB 성능 비교 |
| GET | `/api/performance/stress-test` | 동시성 부하 테스트 |

### 🔍 모니터링 API  
| 메서드 | URL | 설명 |
|--------|-----|------|
| GET | `/api/cache/stats` | 캐시 통계 조회 |
| DELETE | `/api/cache/clear` | 캐시 초기화 |
| GET | `/api/health/redis` | Redis 상태 확인 |

## 🚀 실습 시나리오

### 시나리오 1: 기본 캐시 동작 확인

```bash
# 1단계: 첫 번째 조회 (캐시 미스)
curl -X GET http://localhost:8080/api/todos
# 로그: "🔍 DB에서 전체 할 일 목록 조회 (캐시 미스)"

# 2단계: 두 번째 조회 (캐시 히트)  
curl -X GET http://localhost:8080/api/todos
# 로그 없음 (메서드 실행 안됨, Redis에서 바로 반환)

# 3단계: Redis에서 직접 확인
docker exec -it redis redis-cli
127.0.0.1:6379> KEYS *
1) "todos::all"
127.0.0.1:6379> TTL "todos::all"
(integer) 567  # 남은 만료 시간
```

### 시나리오 2: 캐시 무효화 테스트

```bash
# 1단계: 캐시 생성
curl -X GET http://localhost:8080/api/todos

# 2단계: 새 할 일 추가 (캐시 무효화)
curl -X POST http://localhost:8080/api/todos \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Redis 캐시 테스트",
    "description": "캐시 무효화 동작 확인"
  }'
# 로그: "📝 새 할 일 생성: Redis 캐시 테스트 (모든 목록 캐시 무효화)"

# 3단계: 다시 조회 (캐시 재생성)
curl -X GET http://localhost:8080/api/todos  
# 로그: "🔍 DB에서 전체 할 일 목록 조회 (캐시 미스)"
```

### 시나리오 3: 성능 비교 테스트

```bash
# 1단계: 테스트 데이터 생성
curl -X POST "http://localhost:8080/api/performance/bulk-create?count=100"

# 2단계: 캐시 vs DB 성능 비교
curl -X GET "http://localhost:8080/api/performance/benchmark/cache-vs-db?iterations=50"

# 응답 예시:
{
  "success": true,
  "data": {
    "iterations": 50,
    "dbAverageTimeMs": 15.4,
    "cacheAverageTimeMs": 1.2,
    "performanceImprovement": 92.2,
    "speedupRatio": 12.8
  }
}
# 캐시가 12.8배 빠름!
```

## 📊 실제 응답 예제

### GET /api/todos 응답

```json
{
  "success": true,
  "message": "요청이 성공적으로 처리되었습니다",
  "data": [
    {
      "id": 1,
      "title": "Redis 공부하기",
      "description": "캐시 시스템 이해하기",
      "completed": false,
      "createdAt": "2024-08-30T10:30:00",
      "updatedAt": "2024-08-30T10:30:00"
    }
  ],
  "timestamp": "2024-08-30 13:30:15"
}
```

### GET /api/cache/stats 응답

```json
{
  "success": true,
  "data": {
    "totalRequests": 1250,
    "cacheHits": 1000,
    "cacheMisses": 250,
    "hitRate": 80.0,
    "redisMemoryUsed": 2048576,
    "redisMemoryHuman": "2.00M",
    "totalKeys": 15
  }
}
```

## 🔨 Curl 명령어 모음

```bash
# === 기본 CRUD 테스트 ===

# 1. 전체 조회
curl -X GET http://localhost:8080/api/todos

# 2. 특정 ID 조회
curl -X GET http://localhost:8080/api/todos/1

# 3. 새 할 일 생성
curl -X POST http://localhost:8080/api/todos \
  -H "Content-Type: application/json" \
  -d '{
    "title": "새로운 할 일",
    "description": "상세 설명"
  }'

# 4. 할 일 수정
curl -X PUT http://localhost:8080/api/todos/1 \
  -H "Content-Type: application/json" \
  -d '{
    "title": "수정된 할 일",
    "description": "수정된 설명",
    "completed": true
  }'

# 5. 할 일 삭제
curl -X DELETE http://localhost:8080/api/todos/1

# === 캐시 관리 ===

# 캐시 통계 확인
curl -X GET http://localhost:8080/api/cache/stats

# 캐시 초기화
curl -X DELETE http://localhost:8080/api/cache/clear

# === 성능 테스트 ===

# 대량 데이터 생성
curl -X POST "http://localhost:8080/api/performance/bulk-create?count=1000"

# 성능 벤치마크
curl -X GET "http://localhost:8080/api/performance/benchmark/cache-vs-db?iterations=100"

# 스트레스 테스트
curl -X GET "http://localhost:8080/api/performance/stress-test?threadCount=5&requestsPerThread=20"
```

## 🎯 다음 단계

**다음 문서**: [성능 테스트 가이드](05-performance-testing.md)