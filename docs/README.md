# Todo API with Redis Caching 📝⚡

> Spring Boot + Redis를 활용한 할 일 관리 API 프로젝트

## 🎯 프로젝트 개요

이 프로젝트는 **Redis 캐싱 시스템을 학습**하기 위한 할 일 관리 API입니다.  
Spring Boot의 `@Cacheable`, `@CacheEvict` 어노테이션을 활용하여 데이터베이스 조회 성능을 향상시키는 것이 핵심 목표입니다.

### ✨ 주요 특징
- 🚀 **Redis 캐싱**: 조회 성능 최대 90% 향상
- 📊 **JPA Auditing**: 자동 생성일시/수정일시 관리
- 🔍 **RESTful API**: 표준 HTTP 메서드 준수
- ✅ **입력 검증**: Bean Validation 활용
- 🐳 **Docker Compose**: 개발 환경 간편 구성

## 🛠️ 기술 스택

| 분류 | 기술 | 버전 |
|------|------|------|
| **Framework** | Spring Boot | 3.2.0 |
| **Database** | MySQL | 8.0 |
| **Cache** | Redis | 7.0 |
| **Build Tool** | Gradle | 8.x |
| **Java** | OpenJDK | 17 |
| **Container** | Docker | Latest |

## 📁 프로젝트 구조

```
src/main/java/com/example/todoapi/
├── TodoApiApplication.java          # 메인 애플리케이션 클래스
├── config/                          # 설정 클래스
│   ├── CacheConfig.java            # Redis 캐시 설정
│   └── JpaConfig.java              # JPA Auditing 설정
├── controller/                      # REST API 컨트롤러
│   ├── TodoController.java         # 할 일 API 엔드포인트
│   └── GlobalExceptionHandler.java # 전역 예외 처리
├── dto/                            # 데이터 전송 객체
│   ├── TodoRequestDto.java         # 요청 DTO
│   ├── TodoResponseDto.java        # 응답 DTO
│   └── ApiResponseDto.java         # 공통 응답 형식
├── entity/                         # JPA 엔티티
│   └── Todo.java                   # 할 일 엔티티
├── repository/                     # 데이터 접근 계층
│   └── TodoRepository.java         # 할 일 Repository
└── service/                        # 비즈니스 로직
    └── TodoService.java            # 할 일 서비스 (캐싱 적용)
```

## 🚀 시작하기

### 1. 필수 요구사항
- Java 17 이상
- Docker Desktop
- IDE (IntelliJ IDEA 권장)

### 2. 프로젝트 클론 및 실행

```bash
# 1. 프로젝트 디렉토리로 이동
cd redis-test

# 2. Docker 컨테이너 실행 (MySQL, Redis)
docker-compose up -d

# 3. 컨테이너 상태 확인
docker-compose ps

# 4. Spring Boot 애플리케이션 실행
./gradlew bootRun
```

### 3. 실행 확인

애플리케이션이 성공적으로 실행되면:
- 🌐 **API 서버**: http://localhost:8080
- 🗄️ **MySQL**: localhost:3306
- ⚡ **Redis**: localhost:6379
- 🖥️ **Redis Insight**: http://localhost:8001

## 📚 API 문서

### 기본 URL: `http://localhost:8080/api/todos`

| 메서드 | 엔드포인트 | 설명 | 캐싱 |
|--------|------------|------|------|
| `GET` | `/` | 전체 할 일 목록 조회 | ✅ 캐시 적용 |
| `GET` | `/{id}` | 특정 할 일 조회 | ✅ 캐시 적용 |
| `GET` | `/completed` | 완료된 할 일 목록 | ✅ 캐시 적용 |
| `GET` | `/incomplete` | 미완료 할 일 목록 | ✅ 캐시 적용 |
| `POST` | `/` | 새 할 일 생성 | 🗑️ 캐시 무효화 |
| `PUT` | `/{id}` | 할 일 수정 | 🗑️ 캐시 무효화 |
| `PATCH` | `/{id}/complete` | 할 일 완료 처리 | 🗑️ 캐시 무효화 |
| `DELETE` | `/{id}` | 할 일 삭제 | 🗑️ 캐시 무효화 |
| `GET` | `/search?keyword=` | 할 일 검색 | ❌ 캐시 미적용 |
| `GET` | `/stats` | 통계 조회 | ❌ 캐시 미적용 |

## 🔧 캐시 전략

### TTL (Time To Live) 설정
- **개별 할 일**: 5분 (300초)
- **할 일 목록**: 10분 (600초)
- **기본 TTL**: 5분 (300초)

### 캐시 키 전략
```java
@Cacheable(value = "todos", key = "'all'")        // 전체 목록
@Cacheable(value = "todos", key = "'completed'")  // 완료 목록
@Cacheable(value = "todos", key = "'incomplete'") // 미완료 목록
@Cacheable(value = "todo", key = "#id")           // 개별 할 일
```

### 캐시 무효화 전략
```java
@CacheEvict(value = "todos", allEntries = true)           // 목록 캐시만 삭제
@CacheEvict(value = {"todo", "todos"}, allEntries = true) // 모든 관련 캐시 삭제
```

## 📊 성능 개선 효과

### 캐시 적용 전후 비교

| 상황 | 캐시 미적용 | 캐시 적용 | 개선률 |
|------|-------------|-----------|---------|
| **첫 번째 조회** | ~200ms | ~200ms | 0% |
| **두 번째 조회** | ~200ms | ~5ms | **97.5%** |
| **이후 조회** | ~200ms | ~5ms | **97.5%** |
| **데이터 변경 후** | ~200ms | ~200ms | 0% |

### 캐시 히트율 모니터링
```bash
# Redis CLI로 캐시 상태 확인
docker exec todo-redis redis-cli

# 캐시 키 조회
KEYS *

# 캐시 데이터 조회  
GET todos::all
```

## 🧪 테스트 방법

### Postman 컬렉션 예제

#### 1. 새 할 일 생성
```json
POST http://localhost:8080/api/todos
Content-Type: application/json

{
    "title": "Spring Boot 공부하기",
    "description": "Redis 캐싱 학습 완료하기"
}
```

#### 2. 전체 목록 조회 (캐시 테스트)
```json
GET http://localhost:8080/api/todos

# 첫 번째 요청: DB 조회 (~200ms)
# 두 번째 요청: Redis 캐시 조회 (~5ms)
```

#### 3. 캐시 무효화 테스트
```json
# 1단계: 목록 조회 (캐시에 저장됨)
GET http://localhost:8080/api/todos

# 2단계: 새 할 일 추가 (캐시 삭제됨)
POST http://localhost:8080/api/todos
{
    "title": "새로운 할 일",
    "description": "캐시 테스트"
}

# 3단계: 다시 목록 조회 (DB에서 최신 데이터)
GET http://localhost:8080/api/todos
```

## 🔍 모니터링 및 디버깅

### 1. 애플리케이션 로그
```bash
# 캐시 히트/미스 로그 확인
tail -f logs/application.log | grep "데이터베이스에서"
```

### 2. Redis Insight 활용
1. 브라우저에서 http://localhost:8001 접속
2. Redis 서버 연결: `todo-redis:6379`
3. 실시간 캐시 데이터 모니터링

### 3. MySQL 데이터 확인
```bash
docker exec -it todo-mysql mysql -u todouser -ptodopassword -D todoapp

# 테이블 구조 확인
DESCRIBE todos;

# 데이터 조회
SELECT * FROM todos ORDER BY created_at DESC;
```

## 🚨 트러블슈팅

### 자주 발생하는 문제들

#### 1. Docker 포트 충돌
```bash
# 문제: 포트 3306이 이미 사용 중
# 해결: 기존 MySQL 서비스 중지 또는 포트 변경

netstat -ano | findstr :3306  # 포트 사용 확인
```

#### 2. Redis 연결 실패
```bash
# Redis 컨테이너 상태 확인
docker logs todo-redis

# Redis 연결 테스트
docker exec todo-redis redis-cli ping
```

#### 3. JPA 테이블 생성 실패
```properties
# application.properties에 추가
spring.jpa.hibernate.ddl-auto=create  # 최초 실행 시만
spring.jpa.show-sql=true              # SQL 로그 활성화
```

## 🎓 학습 포인트

### 핵심 개념 정리

#### 1. Spring Cache 추상화
```java
@Cacheable  // 조회 결과를 캐시에 저장
@CacheEvict // 캐시 데이터 삭제
@CachePut   // 캐시 데이터 강제 업데이트
```

#### 2. Redis 직렬화
- **키**: StringRedisSerializer (문자열)
- **값**: GenericJackson2JsonRedisSerializer (JSON)

#### 3. JPA Auditing
```java
@CreatedDate     // 생성 시간 자동 설정
@LastModifiedDate // 수정 시간 자동 설정
@EntityListeners(AuditingEntityListener.class)
```

## 🔜 확장 계획

### Phase 2: 고급 기능
- [ ] 사용자 인증 (JWT)
- [ ] 실시간 알림 (WebSocket)
- [ ] 파일 업로드 기능
- [ ] 이메일 알림

### Phase 3: 운영 환경 대응
- [ ] 모니터링 (Prometheus + Grafana)
- [ ] CI/CD 파이프라인
- [ ] 부하 테스트
- [ ] 보안 강화

## 📞 문의 및 지원

프로젝트에 대한 질문이나 개선 제안은 언제든 환영입니다!

---

**💡 팁**: Redis Insight를 활용하여 캐시 데이터를 실시간으로 모니터링하면서 학습하면 더욱 효과적입니다!
