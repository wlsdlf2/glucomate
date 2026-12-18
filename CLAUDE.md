# 글루코메이트

2030 당뇨 환자(주로 2형)·전단계를 위한 혈당 기록 앱. 기록 → 개인 반응 인사이트 → 한 주 실험 → 결과 확인 루프에, 캐릭터 '말랑이'와 별사탕 보상·방 꾸미기를 얹었다. 포트폴리오 겸 실제 출시 목표.

## 레포 구조

- `backend/` Java · Spring Boot API 서버 (모듈러 모놀리스, Spring Modulith)
- `app/` Flutter 앱 (iOS · Android)
- `docs/` 기획·설계 문서. 작업 전 관련 문서를 먼저 읽는다
  - `docs/notion/` 노션에서 내보낸 원본 (기능 명세, ERD, API, 설정값 표, 테스트 전략 등)
  - `docs/roadmap.md` 남은 단계와 노션 로드맵에 없던 작업의 배정, 앱 작업 시점
  - `docs/phaseN-issues.md` 단계별 작업 목록 (Phase 1 · 2 완료)

## 스택

- Java · Spring Boot, Spring Modulith, Spring Data JPA + Flyway, PostgreSQL, Redis
- Spring AI (문구 다듬기에만 사용), FCM, springdoc-openapi(Swagger)
- 테스트: JUnit 5, AssertJ, Mockito, Testcontainers(PostgreSQL), Spring Modulith Test, MockMvc, JaCoCo
- 버전은 새로 고르기 전에 호환성을 확인하고, 정한 버전은 `docs/decisions.md`에 적는다

## 반드시 지킬 규칙

### TDD
- 도메인 규칙(페어링, 공복 판정, 인사이트 최소 조건, 실험 판정, 알림 빈도, 별사탕 지급)은 **실패하는 테스트를 먼저** 쓴다. 구현은 테스트를 통과하는 최소한으로, 그다음 리팩터링
- 커밋은 `test:` → `feat:` → `refactor:` 순서로 나눈다. 테스트와 구현을 한 커밋에 섞지 않는다
- 테스트 이름은 한글 `@DisplayName`으로 규칙을 문장처럼: "식사 151분 후 측정값은 식후 값으로 연결되지 않는다"
- 경계값은 `@ParameterizedTest`로. 값은 `docs/notion/`의 설정값 표에 있는 '테스트 경계' 열을 따른다
- DB 테스트는 H2가 아니라 Testcontainers PostgreSQL

### 설계
- 모듈(record, insight, mission, medication, reward, notification, auth, user)끼리는 **공개 서비스와 이벤트로만** 소통한다. 다른 모듈의 리포지토리·엔티티를 직접 쓰지 않는다
- 도메인 규칙은 Spring·DB에 의존하지 않는 순수 클래스로 둔다
- 현재 시각은 `java.time.Clock`을 주입받는다. `LocalDateTime.now()` 직접 호출 금지
- 숫자 기준(90~150분, 8시간, 하루 상한 15 등)은 하드코딩하지 않고 `glucomate.*` 설정 키로 둔다. 키 이름은 설정값 표를 따른다
- DB 시간은 UTC(`timestamptz`), 하루·끼니 구분은 사용자 타임존 기준
- 스키마 변경은 Flyway 마이그레이션으로만

### 건강정보 · 안전
- 로그, 에러 메시지, 예외 메시지에 혈당 수치·약 이름·메모를 남기지 않는다
- 다른 사용자의 리소스 요청은 404 (403 아님)
- 별사탕 보상은 행동에만 준다. 혈당 수치에 따라 보상이 달라지는 코드를 만들지 않는다
- 화면·알림·AI 문구에 쓰지 않는 말: 예측, 치료, 개선 효과, 위험해요, 비정상, 약 용량·복용 지시
- 외부 AI에는 혈당 수치·메모·사용자 식별자를 보내지 않는다

### API
- 에러 응답: `{code, message, traceId, errors?}`, code는 `docs/notion/`의 API 명세 에러 코드 목록을 쓴다
- 생성 요청은 `clientRequestId`로 멱등 처리 (같은 키+같은 내용 → 200 기존 기록, 다른 내용 → 409)
- Swagger UI는 local·dev 프로필에서만 노출

## 작업 방식

- 기능 하나를 시작할 때는 먼저 계획을 보여주고 승인받은 뒤 진행한다
- 테스트를 먼저 보여주고, 테스트가 요구사항을 맞게 담았는지 확인받은 뒤 구현한다
- 문서와 다르게 구현해야 하면 멈추고 이유를 말한다. 결정되면 `docs/decisions.md`에 기록한다
- 시크릿(API 키, 비밀번호)은 커밋하지 않는다. 환경 변수나 `.env`(커밋 제외)로

## 명령어

- 처음 한 번: `.env.example`을 `.env`로 복사하고 `DB_PASSWORD` 채우기 (포트가 겹치면 `DB_PORT`, `SERVER_PORT` 변경)
- 로컬 DB: `docker compose up -d --wait` (레포 루트)
- 앱 실행: `cd backend && ./gradlew bootRun --args='--spring.profiles.active=local'` (`.env`를 자동으로 읽음)
- 상태 확인: `curl localhost:8080/api/v1/actuator/health`, Swagger UI는 `/api/v1/swagger-ui/index.html` (local · dev만). API는 모두 `/api/v1` 아래
- 전체 테스트: `cd backend && ./gradlew test` (Docker 실행 중이어야 함: Testcontainers)
  - 시작 전에 Docker가 15초 안에 응답하는지 확인하고, 응답이 없으면 바로 실패한다. 로컬 Docker Desktop이 멈췄으면 종료 → `wsl --shutdown` → 다시 시작
  - Docker가 필요 없는 순수 도메인 테스트만: `./gradlew test -PskipDockerCheck --tests 'com.glucomate.record.domain.*'`
- 모듈 의존 그림: 테스트 후 `backend/build/spring-modulith-docs/` (PlantUML)
- 빌드: `cd backend && ./gradlew build`
- 앱: `cd app && flutter test` · `flutter analyze` · `dart format lib test`, 실행 방법은 `app/README.md`
