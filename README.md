# 🚀 Spring Boot + Redis 캐시 시스템 완벽 가이드

## 📋 프로젝트 소개

이 프로젝트는 **Redis 초보자**도 쉽게 이해하고 활용할 수 있는 **Spring Boot + Redis 캐시 시스템**의 완전한 구현체입니다.

### 🎯 프로젝트 목표
- Redis 캐시의 기본 개념부터 고급 활용까지 학습
- 실제 프로덕션 환경에 적용 가능한 견고한 캐시 시스템 구축
- 성능 최적화와 에러 처리가 포함된 완전한 솔루션 제공

### 🏗️ 시스템 아키텍처

```
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│   프론트엔드     │────│  Spring Boot    │────│      MySQL      │
│   (웹브라우저)   │    │   애플리케이션   │    │   (메인 DB)     │
└─────────────────┘    └─────────┬───────┘    └─────────────────┘
                                 │
                                 ▼
                       ┌─────────────────┐
                       │      Redis      │
                       │   (캐시 저장소)  │
                       └─────────────────┘
```

### ✨ 주요 기능

#### 🔥 핵심 캐시 기능
- **@Cacheable**: 조회 데이터 자동 캐싱
- **@CacheEvict**: 데이터 변경 시 캐시 무효화
- **TTL 설정**: 캐시 데이터 만료 시간 관리
- **캐시 키 전략**: SpEL 표현식을 이용한 동적 키 생성

#### 🛡️ 견고성 & 안정성
- **Fallback 시스템**: Redis 장애 시 로컬 캐시 자동 전환
- **에러 처리**: 캐시 실패 시 DB 조회로 자동 fallback
- **헬스체크**: Redis 연결 상태 실시간 모니터링

#### 📊 성능 분석 도구
- **캐시 히트율 측정**: 실시간 캐시 효율성 모니터링
- **성능 벤치마크**: 캐시 vs DB 성능 비교 도구
- **스트레스 테스트**: 동시 사용자 부하 테스트

#### 🧪 완전한 테스트 커버리지
- **단위 테스트**: Service 레이어 완전 테스트
- **통합 테스트**: Controller + Cache 통합 테스트
- **성능 테스트**: 캐시 효과 검증 테스트

## 🏃‍♂️ 빠른 시작

### 1️⃣ 필수 요구사항
```bash
# 필요한 소프트웨어
- Java 17+
- Docker & Docker Compose
- Git
```

### 2️⃣ 프로젝트 클론 및 실행
```bash
# 1. 프로젝트 클론
git clone <repository-url>
cd redis-test

# 2. Docker로 Redis & MySQL 실행
docker-compose up -d

# 3. 애플리케이션 실행
./gradlew bootRun
```

### 3️⃣ 첫 번째 API 테스트
```bash
# 할 일 목록 조회 (첫 번째 호출 - 캐시 미스)
curl http://localhost:8080/api/todos

# 할 일 생성
curl -X POST http://localhost:8080/api/todos \
  -H "Content-Type: application/json" \
  -d '{"title": "첫 번째 할 일", "description": "Redis 캐시 테스트"}'

# 할 일 목록 재조회 (두 번째 호출 - 캐시 히트!)
curl http://localhost:8080/api/todos
```

## 📚 상세 문서 가이드

### 🔰 초보자를 위한 단계별 가이드
1. [Redis 캐시 기본 개념](docs/01-redis-basics.md) - Redis가 무엇이고 왜 필요한가?
2. [Spring Boot Redis 설정](docs/02-spring-boot-redis-setup.md) - 처음부터 끝까지 설정하기
3. [캐시 전략 이해하기](docs/03-cache-strategies.md) - 언제, 어떻게 캐시할 것인가?
4. [API 사용법 가이드](docs/04-api-usage-guide.md) - 실제 사용 예제들

### 🔧 개발자를 위한 고급 가이드  
5. [성능 테스트 및 최적화](docs/05-performance-testing.md) - 캐시 효과 측정하기
6. [에러 처리 및 Fallback](docs/06-error-handling.md) - 장애 상황 대응 방법
7. [확장 및 커스터마이징](docs/07-extension-guide.md) - 프로젝트 확장하기

### 📊 코드 분석 가이드
8. [주요 클래스 상세 분석](docs/08-code-analysis.md) - 코드 하나하나 뜯어보기

## 🌟 학습 로드맵

### 🥉 **초급자 (Redis 처음 접하는 분들)**
1. `docs/01-redis-basics.md` 읽기
2. Docker로 Redis 실행해보기  
3. 간단한 API 호출해보기
4. 캐시가 어떻게 동작하는지 관찰하기

### 🥈 **중급자 (Spring Boot 경험자)**
1. `docs/02-spring-boot-redis-setup.md` 설정 분석
2. `docs/03-cache-strategies.md` 캐시 전략 이해
3. 코드 수정해서 다른 캐시 전략 적용해보기
4. 성능 테스트 실행해보기

### 🥇 **고급자 (실무 적용 준비)**
1. `docs/06-error-handling.md` Fallback 시스템 이해
2. 프로덕션 환경 설정 최적화
3. 모니터링 시스템 구축
4. 커스텀 캐시 전략 구현

## 🎯 실습 예제들

### 예제 1: 기본 캐시 동작 확인
```bash
# 터미널 1: 애플리케이션 로그 모니터링
./gradlew bootRun

# 터미널 2: API 테스트
curl http://localhost:8080/api/todos  # 캐시 미스 - DB 조회
curl http://localhost:8080/api/todos  # 캐시 히트 - 메모리에서 조회
```

### 예제 2: 캐시 무효화 테스트  
```bash
# 1. 캐시 생성
curl http://localhost:8080/api/todos

# 2. 새 할 일 추가 (캐시 무효화됨)
curl -X POST http://localhost:8080/api/todos \
  -H "Content-Type: application/json" \
  -d '{"title": "새 할 일"}'

# 3. 다시 조회 (새로 캐시 생성)
curl http://localhost:8080/api/todos
```

### 예제 3: 성능 벤치마크 실행
```bash
# 캐시 vs DB 성능 비교
curl "http://localhost:8080/api/performance/benchmark/cache-vs-db?iterations=100"

# 스트레스 테스트 실행  
curl "http://localhost:8080/api/performance/stress-test?threadCount=10&requestsPerThread=50"
```

## 📁 프로젝트 구조

```
src/
├── main/java/com/example/todoapi/
│   ├── config/          # 설정 클래스들
│   │   ├── CacheConfig.java           # Redis 캐시 설정
│   │   └── CacheFallbackConfig.java   # Fallback 처리 설정
│   ├── controller/      # REST API 컨트롤러
│   │   ├── TodoController.java        # 메인 할 일 API
│   │   └── performance/
│   │       └── PerformanceTestController.java  # 성능 테스트 API
│   ├── service/         # 비즈니스 로직 (캐시 적용됨)
│   │   └── TodoService.java
│   ├── entity/          # JPA 엔티티
│   │   └── Todo.java
│   ├── repository/      # 데이터 접근 계층
│   │   └── TodoRepository.java
│   ├── monitoring/      # 모니터링 관련
│   │   ├── aspect/      # 캐시 모니터링 AOP
│   │   ├── service/     # 캐시 통계 서비스  
│   │   └── controller/  # 모니터링 API
│   └── health/          # 헬스체크 API
├── test/                # 테스트 코드
│   ├── service/         # 서비스 단위 테스트
│   ├── controller/      # 컨트롤러 통합 테스트
│   └── cache/          # 캐시 통합 테스트
└── resources/
    ├── application.properties      # 기본 설정
    └── application-test.properties # 테스트 설정
```

## 🤝 기여하기

이 프로젝트는 Redis 초보자들의 학습을 돕기 위한 오픈소스 프로젝트입니다.

### 기여 방법
1. Issues에 개선 아이디어 제안
2. 문서 오타나 설명 개선 PR
3. 새로운 예제나 테스트 케이스 추가
4. 성능 최적화 제안

## 📞 지원 및 문의

- **Issues**: [GitHub Issues](https://github.com/your-repo/issues)
- **Discussions**: 질문이나 토론은 GitHub Discussions 활용
- **Wiki**: 추가 팁과 트러블슈팅 가이드

## 📋 체크리스트 - 학습 완료 확인

- [ ] Redis 기본 개념 이해
- [ ] Spring Boot Redis 설정 방법 숙지
- [ ] @Cacheable, @CacheEvict 어노테이션 활용
- [ ] 캐시 키 전략 설계
- [ ] TTL 설정 및 관리
- [ ] Fallback 시스템 동작 원리 이해
- [ ] 성능 테스트 실행 및 결과 분석
- [ ] 에러 상황 대응 방법 숙지
- [ ] 실제 프로젝트에 적용 계획 수립

---

**🎉 축하합니다!** 

이 프로젝트를 통해 Redis 캐시 시스템의 전반적인 내용을 학습하셨습니다. 
이제 실제 프로젝트에 적용하여 애플리케이션 성능을 크게 향상시킬 수 있을 것입니다!

**다음 단계**: [Redis 기본 개념 문서](docs/01-redis-basics.md)로 시작하세요! 🚀