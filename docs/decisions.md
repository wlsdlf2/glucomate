# 개발 결정 기록

| 날짜 | 결정 | 이유 |
| --- | --- | --- |
| 2026-12-16 | 레포 하나에 backend · app · docs를 둠 | API 명세를 양쪽이 함께 보고, 포트폴리오 링크를 하나로 |
| 2026-12-16 | Java 21 (LTS) | 로컬 설치 버전. Boot 4.2 · Spring AI 2.1 모두 지원. 25로 올릴 때는 toolchain 한 줄만 바꾸면 됨 |
| 2026-12-16 | Spring Boot 4.2.0, Gradle 9.9.4 (Kotlin DSL) | 최신 안정판. 4.0은 2026-12-31 오픈소스 지원 종료. Modulith · Spring AI · springdoc 최신판이 모두 4.2 기준 |
| 2026-12-16 | Spring Modulith 2.2.0 | Boot 4.2 · Framework 7.1 기준 빌드. Boot BOM이 관리하지 않아 `spring-modulith-bom`을 직접 가져옴 (Initializr 기본값 2.2.0-M1 대신 GA로 고정) |
| 2026-12-16 | Spring AI 2.1.0 (BOM만, 스타터는 미션 문구 기능에서 추가) | 2.1은 Boot 4.2, 2.0은 Boot 4.1 기준이라 Boot 버전과 함께 맞춰야 함. 버전만 먼저 고정 |
| 2026-12-16 | springdoc-openapi 3.3.0 | 공식 호환표에서 Boot 4.2.x ↔ 3.2.1~3.3.x. 기본은 꺼두고 local · dev 프로필에서만 켬 |
| 2026-12-16 | PostgreSQL 18 (`postgres:18-alpine`) | 현재 최신 메이저, RDS 지원. 로컬 · 테스트 · 운영을 같은 메이저로 맞춤 |
| 2026-12-16 | 첫 Flyway 마이그레이션은 Modulith 이벤트 발행 기록 테이블(v2 스키마, archive 포함) | 스키마는 Flyway로만 관리하므로 Modulith 자동 생성을 끄고 직접 마이그레이션. JPA 엔티티가 두 테이블을 매핑해 `ddl-auto: validate`에 둘 다 필요 |
| 2026-12-16 | 로컬 DB · 서버 포트는 `.env`의 `DB_PORT` · `SERVER_PORT`로 바꿀 수 있게 함 (기본 5432 · 8080) | 다른 프로젝트 컨테이너와 포트가 겹칠 수 있음 |
| 2026-12-16 | 모든 모듈의 `package-info.java`에 `@ApplicationModule(displayName = ...)`을 붙여 모듈을 명시 | Modulith는 클래스가 없는 패키지를 모듈로 보지 않음. 애너테이션이 없으면 빈 모듈 8개가 검증 대상에서 빠지는 것을 `ModularityTests`가 잡음 |
| 2026-12-16 | `common`은 OPEN 모듈, 나머지 8개는 CLOSED | common.error 같은 공통 하위 패키지를 모든 모듈이 쓰도록. 대신 common에 도메인 규칙을 두지 않음 |
| 2026-12-16 | 통합 테스트는 `@IntegrationTest`(Testcontainers `postgres:18-alpine` + TestClock) 하나로 묶음 | 설정이 같아 컨텍스트 · 컨테이너를 공유하고, TestClock은 테스트마다 기본 시각(2026-12-16T00:00Z)으로 초기화 |
| 2026-12-16 | CI: GitHub Actions `backend-ci`, 모든 PR · main push에서 `./gradlew build` (경로 필터 없음) | 경로 필터를 걸면 문서만 바꾼 PR에서 필수 체크가 뜨지 않아 머지가 막힘 |
| 2026-12-16 | 외부 action은 커밋 SHA로 고정, 테스트 결과 체크는 `mikepenz/action-junit-report` | 태그 변조 대비. 실패한 테스트의 한글 이름 · 위치가 PR에 바로 보임 |
| 2026-12-16 | JaCoCo는 리포트만(모듈별 표는 job summary, HTML은 artifact), 커버리지 기준선 없음 | 9번 테스트 전략: 숫자를 목표로 하지 않음 |
| 2026-12-16 | 레포를 public으로 전환, 커밋 이메일은 GitHub noreply 주소 사용 | 무료 플랜에서 브랜치 보호를 쓰려면 public이어야 함. 포트폴리오 공개 링크. 개인 이메일 노출 방지 (기존 이력은 다시 써서 새 레포로 옮김) |
| 2026-12-16 | main 보호: PR 필수, `build` · `테스트 결과` 체크 통과 필수, 최신 main 기준, 관리자도 예외 없음, force push · 삭제 금지, 리뷰 대화 해결 필수 | 1인 개발이라 승인 리뷰 수는 0 (본인 PR 머지 가능해야 함) |
| 2026-12-16 | 머지 방식: merge commit · rebase만 허용, squash 끔. 머지 후 브랜치 자동 삭제 | squash하면 test → feat → refactor 커밋 순서가 main 이력에서 사라짐 |
| 2026-12-16 | 코드 리뷰 봇은 Claude Code GitHub Action (`claude-review`: PR 자동 리뷰, `claude`: 댓글 `@claude` 호출). CodeRabbit은 사용 안 함 | CodeRabbit 무료는 스타 10개 미만 레포에서 자동 리뷰가 없고 시간당 1회 제한. Gemini Code Assist 무료 GitHub 앱은 2026-07 종료. Claude는 CLAUDE.md를 그대로 리뷰 기준으로 씀. 구독 토큰 사용, 포크 PR · 소유자 외 댓글에는 반응하지 않음. 참고용이라 필수 체크에 넣지 않음 |
| 2026-12-16 | 페어링 경계는 `Duration`으로 초 단위까지 비교 (식후 150분 00초 포함 · 150분 01초 제외, 식전 30분 00초 전 포함) | 분 단위로 내림하면 150분 59초도 포함돼 설정값 표의 '151분 제외'와 어긋남 |
| 2026-12-16 | 식후 후보가 120분에서 같은 거리면 더 이른 값을 고름 (예: 110분 · 130분 → 110분) | 문서에 기준 없음. 입력 순서와 상관없이 항상 같은 결과가 나오게 |
| 2026-12-16 | 페어링은 측정 구분(context)을 보지 않고 시각만 봄 | 기능 명세가 시각으로만 정의. '식후'로 골랐어도 60분 값은 짝이 아니고, '기타'여도 120분 값은 짝 |
| 2026-12-16 | 식후 측정 알림의 사용자 설정은 페어링 창(90~150분) 안에서만 고르게 함 (예: 1시간 30분 · 2시간 · 2시간 30분). 실제 제한은 알림 기능에서 구현 | 기능 명세는 '사용자 설정 가능'인데 창 밖으로 설정하면 알림대로 재도 페어 · 별사탕 · 인사이트가 생기지 않음. 상승폭을 같은 조건(식후 2시간 전후)에서 비교하려고 창은 고정 |
| 2026-12-17 | 설정 키는 모듈마다 자기 `@ConfigurationProperties`로 둠 (예: record 모듈의 `PairingProperties` = `glucomate.pairing.*`). 설정값 표 예시의 `GlucomateProperties` 하나로 모으지 않음 | 하나로 모으면 common에 모든 모듈의 설정이 모이고 각 모듈이 그 클래스에 의존하게 됨. 키 이름은 표 그대로 유지 |
| 2026-12-17 | 페어링 규칙은 '그날 공복 값'과 '같은 날 식사'를 입력으로 받고, 타임존 계산은 하지 않음 | 하루 경계와 가장 이른 공복 값 고르기는 공복 판정 규칙의 책임. 페어링은 시각 비교만 |
| 2026-12-17 | 에러 코드: common에는 `ErrorCode` 인터페이스와 `CommonErrorCode`만 두고, 영역별 코드는 각 모듈이 enum으로 만들어 `ErrorCodes` 빈으로 등록. 같은 code가 두 번 등록되면 시작 시 실패 | 이슈 문구(목록 전체를 enum 하나로)와 다름. common에 도메인 지식이 쌓이지 않게, 설정 클래스와 같은 원칙(모듈별) |
| 2026-12-17 | 필드 에러 코드는 검증 애너테이션의 `message`에 에러 코드를 적어 정함 (예: `@Min(value = 20, message = "GLUCOSE_VALUE_OUT_OF_RANGE")`). 등록되지 않은 메시지는 `VALIDATION_FAILED` | 별도 매핑 표 없이 DTO에서 바로 보임. 사용자 문구는 에러 코드 enum 한곳에서 관리 |
| 2026-12-17 | 공통 코드에 `METHOD_NOT_ALLOWED`(405) · `UNSUPPORTED_MEDIA_TYPE`(415) 추가. 그 밖의 Spring MVC 4xx(JSON 형식 오류, 필수 파라미터 없음 등)는 400 `VALIDATION_FAILED`, 5xx는 `INTERNAL_ERROR` | API 명세 목록에 없음. HTTP 상태와 code의 의미를 맞춤. 정상 앱 사용에서는 생기지 않는 개발용 에러 |
| 2026-12-17 | traceId는 직접 만든 `TraceIdFilter`가 요청마다 UUID(하이픈 없는 32자리)로 만들어 MDC와 `X-Trace-Id` 헤더에 넣음. 클라이언트가 보낸 값은 쓰지 않음. Micrometer Tracing은 쓰지 않음 | 서버가 하나라 분산 추적이 필요 없고, 의존성 · 테스트 설정이 없음. 클라이언트 값을 로그에 쓰면 로그 조작 위험. 필요해지면 필터만 교체 |
| 2026-12-17 | 로그에는 code · 필드 이름 · 예외 종류만 남기고 Spring 예외의 `getMessage()`는 찍지 않음 | 검증 예외 메시지에 거절된 값(혈당 수치)이 들어 있음 (docs/bug-log.md) |
| 2026-12-17 | 5xx 로그는 스택 트레이스를 남기되 메시지를 지운 복사본(`RedactedException`, 원인 예외까지)으로 남김 | 예외 메시지에 DB 행 값 등 건강정보가 들어갈 수 있음. 예외 종류만 남기면 발생 위치를 몰라 디버깅이 어려움 (PR #7 리뷰) |
