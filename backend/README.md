# backend

글루코메이트 API 서버. Java 21 · Spring Boot 4.2 · Spring Modulith 2.2 (버전과 이유는 `docs/decisions.md`)

## 로컬 실행

```bash
cp .env.example .env            # 레포 루트에서, DB_PASSWORD 채우기
docker compose up -d --wait     # PostgreSQL 18
cd backend
./gradlew bootRun --args='--spring.profiles.active=local'
curl localhost:8080/api/v1/actuator/health   # {"status":"UP"}, API는 모두 /api/v1 아래
```

## 모듈

`com.glucomate` 아래 최상위 패키지 하나가 Spring Modulith 모듈 하나다.
모듈끼리는 공개 서비스와 이벤트로만 소통한다.

| 패키지 | 책임 |
| --- | --- |
| common | 공통 설정 · 예외 · 시간(Clock) |
| auth | 소셜 로그인, 토큰 |
| user | 프로필, 목표 범위, 동의, 탈퇴 |
| record | 혈당 · 식사 · 운동 기록, 페어링 |
| insight | 반응 패턴 계산 |
| mission | 실험 생성 · 진행 · 판정 |
| medication | 복약 일정 · 체크 |
| reward | 별사탕 원장 · 상점 · 방 |
| notification | 푸시 예약 · 발송 |

## 프로필

| 프로필 | 차이 |
| --- | --- |
| (기본) | DB 접속 정보는 환경 변수 `DB_URL` · `DB_USERNAME` · `DB_PASSWORD` 필수, Swagger 꺼짐 |
| local | DB 기본값 `localhost:${DB_PORT}/glucomate`, Swagger 켜짐 |
| dev | Swagger 켜짐 |
| prod | 운영. `PUSH_PROVIDER`까지 필수, 종료할 때 진행 중 요청을 기다림 (`docs/deploy.md`) |

## 스키마

Flyway 마이그레이션(`src/main/resources/db/migration`)으로만 바꾼다. JPA는 `ddl-auto: validate`.
