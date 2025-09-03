# 할 일 관리 API + 캐싱 시스템 MVP 태스크

## 🎯 Phase 1: 기본 프로젝트 설정 (30분)

### Task 1.1: 스프링부트 프로젝트 생성
- [ ] Spring Boot 3.x 프로젝트 생성
- [ ] 필요한 의존성 추가:
  - `spring-boot-starter-web`
  - `spring-boot-starter-data-jpa` 
  - `spring-boot-starter-data-redis`
  - `spring-boot-starter-cache`
  - `mysql-connector-j` (MySQL 드라이버)
- [ ] `application.properties` 기본 설정

### Task 1.2: Docker Compose 환경 구성
- [ ] `docker-compose.yml` 파일 생성
  - MySQL 8.0 컨테이너 설정
  - Redis 7.0 컨테이너 설정
  - 네트워크 및 볼륨 설정
- [ ] `docker-compose up -d` 실행
- [ ] MySQL 및 Redis 컨테이너 상태 확인

### Task 1.3: 데이터베이스 연결 설정
- [ ] MySQL 연결 설정 (`application.properties`)
- [ ] Redis 연결 설정 (`application.properties`)
- [ ] 연결 테스트 및 health check

### Task 1.3: 캐시 설정
- [ ] `@EnableCaching` 어노테이션 추가
- [ ] `RedisCacheManager` 설정
- [ ] 캐시 키 전략 및 TTL 설정

---

## 🏗️ Phase 2: 기본 할 일 API 구현 (45분)

### Task 2.1: 엔티티 및 Repository
- [ ] `Todo` 엔티티 클래스 생성
  ```java
  // id, title, completed, createdAt, updatedAt
  ```
- [ ] `TodoRepository` 인터페이스 생성 (JPA)
- [ ] MySQL 데이터베이스 및 테이블 생성 확인
- [ ] JPA DDL 설정 및 초기 데이터 확인

### Task 2.2: 기본 CRUD Service
- [ ] `TodoService` 클래스 생성
- [ ] 캐싱 없는 기본 CRUD 메서드 구현:
  - `getAllTodos()`
  - `getTodoById(Long id)`
  - `createTodo(TodoRequest request)`
  - `updateTodo(Long id, TodoRequest request)`
  - `deleteTodo(Long id)`

### Task 2.3: REST Controller
- [ ] `TodoController` 클래스 생성
- [ ] REST API 엔드포인트 구현:
  - `GET /api/todos` - 전체 조회
  - `GET /api/todos/{id}` - 단건 조회  
  - `POST /api/todos` - 생성
  - `PUT /api/todos/{id}` - 수정
  - `DELETE /api/todos/{id}` - 삭제

### Task 2.4: API 테스트
- [ ] Postman으로 모든 API 엔드포인트 테스트
- [ ] 더미 데이터 생성 및 CRUD 동작 확인

---

## ⚡ Phase 3: 캐싱 적용 (60분)

### Task 3.1: 조회 캐싱 적용
- [ ] `@Cacheable` 어노테이션을 `getAllTodos()`에 적용
  - 캐시 이름: `"todos"`
  - TTL: 5분
- [ ] `@Cacheable` 어노테이션을 `getTodoById()`에 적용
  - 캐시 이름: `"todo"`
  - 키: `"#id"`

### Task 3.2: 캐시 무효화 적용
- [ ] `@CacheEvict` 어노테이션을 수정/삭제 메서드에 적용:
  - `createTodo()`: `allEntries=true`로 전체 목록 캐시 삭제
  - `updateTodo()`: 특정 ID 캐시 + 전체 목록 캐시 삭제
  - `deleteTodo()`: 특정 ID 캐시 + 전체 목록 캐시 삭제

### Task 3.3: 캐시 동작 확인
- [ ] Redis CLI 또는 Redis Insight로 캐시 데이터 확인
- [ ] API 호출 시 캐시 키 생성/삭제 모니터링
- [ ] 로그에서 캐시 히트/미스 확인

---

## 📊 Phase 4: 성능 측정 및 모니터링 (45분)

### Task 4.1: 캐시 통계 수집
- [ ] `CacheManager` 빈 등록 및 통계 활성화
- [ ] 캐시 히트율 측정 로직 구현
- [ ] `CacheEventListener` 구현 (선택사항)

### Task 4.2: 성능 비교 테스트
- [ ] 대량 데이터 생성 API 추가 (`POST /api/todos/bulk`)
- [ ] 캐시 적용 전/후 응답시간 측정
  - 첫 번째 조회: DB 조회 시간
  - 두 번째 조회: 캐시 조회 시간
- [ ] JMeter 또는 간단한 스크립트로 부하 테스트

### Task 4.3: 모니터링 엔드포인트
- [ ] 캐시 통계 조회 API 구현 (`GET /api/cache/stats`)
- [ ] 캐시 수동 삭제 API 구현 (`DELETE /api/cache/clear`)
- [ ] 현재 캐시된 데이터 목록 조회 API (선택사항)

---

## 🔍 Phase 5: 고도화 및 검증 (30분)

### Task 5.1: 캐시 전략 최적화
- [ ] 자주 조회되는 데이터와 그렇지 않은 데이터 구분
- [ ] 서로 다른 TTL 설정 테스트
- [ ] 캐시 크기 제한 설정 및 LRU 정책 확인

### Task 5.2: 에러 처리 및 Fallback
- [ ] Redis 서버 다운 시 동작 확인
- [ ] 캐시 실패 시 DB 조회 Fallback 동작 검증
- [ ] 적절한 예외 처리 및 로깅

### Task 5.3: 문서화 및 정리
- [ ] API 문서 작성 (README.md)
- [ ] 캐시 전략 및 성능 개선 효과 정리
- [ ] 다음 단계 (세션 관리) 학습 포인트 정리

---

## ✅ 완료 기준 (Definition of Done)

각 태스크는 다음 조건을 만족해야 완료로 간주:

1. **기능 동작**: 해당 기능이 정상적으로 동작함
2. **테스트 완료**: Postman 또는 단위 테스트로 검증 완료  
3. **로그 확인**: 캐시 히트/미스 로그 확인 가능
4. **문서화**: 중요한 설정이나 발견사항을 메모로 기록

---

## 🎓 학습 목표 달성 체크리스트

- [ ] Redis 기본 설정 및 연결 방법 이해
- [ ] Spring Cache 추상화 어노테이션 사용법 숙지
- [ ] 캐시 키 전략 및 TTL 설정 방법 이해  
- [ ] 캐시 무효화 전략 이해
- [ ] 캐시 성능 개선 효과 체감 및 측정
- [ ] Redis CLI 기본 사용법 습득

---

## 🚀 다음 단계 미리보기

이 MVP를 완료하면 다음과 같은 고급 기능들을 추가할 수 있습니다:

- **조건부 캐싱**: `@Cacheable(condition="...")` 사용
- **커스텀 키 생성기**: 복잡한 캐시 키 로직 구현
- **캐시 워밍업**: 애플리케이션 시작 시 자주 사용되는 데이터 미리 캐싱
- **분산 캐시**: 멀티 인스턴스 환경에서의 캐시 동기화