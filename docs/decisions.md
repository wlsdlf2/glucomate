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
| 2026-12-17 | 인증 의존성: `spring-boot-starter-security` · `spring-boot-starter-oauth2-resource-server` · `spring-boot-starter-security-test` (Boot 4.2.0 관리, Spring Security 7.2.0 · Nimbus JOSE 10.9.1). JWT 라이브러리(jjwt)는 쓰지 않음 | Boot가 버전을 관리하고 토큰 검증이 내장됨. 버전을 따로 고를 필요 없음 (#8 계획 ②) |
| 2026-12-17 | Access 토큰은 HS256, 비밀키는 환경 변수 `JWT_SECRET`(32바이트 이상, 짧으면 시작 실패)로만 받음. 설정 키 `glucomate.auth.access-token-ttl: 30m` · `refresh-token-ttl: 14d` · `jwt-secret` | 서버 하나가 발급 · 검증을 모두 함. 테스트 키는 `src/test/resources/application-test.yml` |
| 2026-12-17 | Access 만료는 Spring 기본 검증(시스템 시계, 60초 허용 오차) 대신 주입받은 `Clock`으로 만료 시각 정각부터 만료 처리 (`AccessTokenValidator`) | Refresh(14일 정각부터 거부)와 경계를 맞추고, TestClock으로 30분 경계를 테스트하기 위함 |
| 2026-12-17 | 만료된 Access는 401 `AUTH_TOKEN_EXPIRED`, 없음 · 형식 오류 · 다른 키 서명은 401 `UNAUTHORIZED`. 서명이 틀리면 만료여도 `UNAUTHORIZED`. `AUTH_TOKEN_EXPIRED`는 `CommonErrorCode`에 둠 | 위조 토큰에 갱신을 시도하게 하지 않음. 토큰 검증이 common.security에 있어 공통 코드로 둠 (API 명세에서는 '인증' 영역) |
| 2026-12-17 | 토큰 발급 경로(`POST /auth/{provider}/login` · `/auth/refresh`)는 붙어 온 Access 토큰을 검사하지 않음. 이 목록(`TokenEndpoints`)을 보안 설정과 API 문서가 함께 씀 | 갱신은 Access가 만료됐을 때 부르므로, 남아 있는 헤더 때문에 갱신이 401로 막히지 않게 함 |
| 2026-12-17 | 토큰 없이 없는 경로를 요청하면 404가 아니라 401. 세션 · CSRF는 쓰지 않음 (STATELESS) | 로그인 전에는 어떤 API가 있는지 드러내지 않음. 토큰을 헤더로만 받아 CSRF 대상이 아님 |
| 2026-12-17 | Refresh는 ERD에 없던 `refresh_tokens` 테이블에 SHA-256 해시로만 저장 (원문은 무작위 256비트, base64url) | 회전 · 재사용 감지는 상태를 정확히 남겨야 해서 Redis보다 DB (#8 계획 ①). DB가 새어도 토큰을 쓸 수 없게 해시로 |
| 2026-12-17 | Refresh 판정 순서: 폐기됨 → 거부(`REFRESH_TOKEN_INVALID`), 이미 사용됨 → 재사용(`REFRESH_TOKEN_REUSED`, 만료 뒤에 와도), 만료 → 거부, 그 밖 → 회전. 재사용이면 그 사용자의 Refresh를 모두 폐기하고, 401을 던져도 폐기는 롤백하지 않음(`noRollbackFor`) | 이미 쓴 토큰이 다시 나타나면 복사됐다는 신호. 전체 폐기는 에러 코드 표의 '전체 세션 폐기' (#8 계획 ④) |
| 2026-12-17 | 같은 Refresh로 동시에 회전하면 "아직 안 쓴 토큰만 사용 처리"하는 UPDATE로 하나만 성공하고 나머지는 재사용으로 처리 | 두 요청이 모두 회전에 성공해 토큰이 둘로 갈라지는 것을 막음 |
| 2026-12-17 | 가짜 소셜 검증(`FakeSocialTokenVerifier`)은 `fake-{소셜 사용자 ID}` 토큰만 통과시키고 local · dev · test 프로필에서만 등록. 운영(prod)에는 구현이 없어 실제 구현 전에는 앱이 시작하지 않음 | 가짜 로그인이 운영에 섞일 수 없게 함 (#8 계획 ⑤) |
| 2026-12-17 | 인증 API 본문 (명세에 없어 정함): 로그인 `{socialToken}` → `{accessToken, accessTokenExpiresAt, refreshToken, refreshTokenExpiresAt, newUser}`, 갱신 `{refreshToken}` → 같은 형식(`newUser` 없음), 로그아웃(Access 필요) `{refreshToken}` → 204. 지원하지 않는 소셜은 400 `VALIDATION_FAILED`. 다른 사용자의 Refresh로 로그아웃하면 204를 돌려주고 아무것도 하지 않음 | 남의 토큰이 있는지 알려주지 않음 |
| 2026-12-17 | 동의 종류에 `AGE_14_OR_OLDER`(만 14세 이상 확인)를 추가. 동의 · 철회마다 `consents`에 행을 추가 | 다른 동의와 함께 확인 시각 이력이 남고 필수 확인 로직이 하나가 됨 (#8 계획 ③) |
| 2026-12-17 | 동의 규칙 (문서에 없어 정함): 처음에는 필수 4개(만 14세 확인 · 약관 · 개인정보 · 민감정보)를 한 번에 모두 동의해야 저장(아니면 400, 저장 안 함). 철회는 마케팅 · 민감정보만(나머지는 탈퇴로 안내). 필수 동의 완료 = 필수 항목마다 동의한 행이 한 번이라도 있음. 약관 버전은 앱이 보낸 값을 저장하고 재동의는 아직 없음 | 반쯤 저장된 상태를 막음. 민감정보 철회 뒤의 제한은 에러 코드 표의 `HEALTH_CONSENT_REVOKED`(기록 API)가 맡음 |
| 2026-12-17 | 로그인한 요청은 필수 동의가 없으면 403 `CONSENT_REQUIRED`. 예외: `/users/me/consents`, `/auth/**`. 확인 인터셉터는 `WebMvcConfigurer`가 아니라 `MappedInterceptor` 빈으로 등록 | `WebMvcConfigurer`는 다른 모듈의 `@WebMvcTest`에도 들어가 동의 서비스가 없다고 컨텍스트가 실패함 |
| 2026-12-17 | 테스트 클래스 안의 테스트 전용 컨트롤러에는 `@TestComponent`를 붙임 | 테스트가 모두 `@Nested`에 있으면 테스트 클래스로 인식되지 않아 전체 앱 테스트의 스캔에 섞임 (docs/bug-log.md) |
| 2026-12-17 | 보안과 무관한 웹 슬라이스 테스트(`TraceIdFilterTest` · `GlobalExceptionHandlerTest`)는 보안 자동 설정을 뺌 | 인증은 common.security 테스트가 맡음. 각 테스트가 자기 관심사만 봄 |
| 2026-12-17 | 같은 소셜 계정의 첫 로그인이 동시에 들어와 유니크 제약(`provider`, `provider_user_id`)에 걸리면, 새 트랜잭션으로 한 번 더 시도해 먼저 만들어진 계정으로 로그인 (200, `newUser=false`) | 로그인 버튼 재탭 · 재시도는 흔한 정상 상황이라 500을 주지 않음. 위반이 난 트랜잭션은 롤백 예정이라 같은 트랜잭션에서 다시 시도할 수 없음 (PR #9 리뷰) |
| 2026-12-17 | 탈퇴한 사용자(`users.status = WITHDRAWN`)의 로그인 · 갱신 차단은 탈퇴 기능(`DELETE /users/me`)을 만들 때 처리: 탈퇴 시 그 사용자의 Refresh를 모두 폐기하고, 다시 로그인하면 막음 | 지금은 탈퇴 기능이 없어 탈퇴 상태의 사용자가 생기지 않음 (PR #9 리뷰) |
| 2026-12-17 | Phase 2 범위를 `docs/phase2-issues.md`(7~14번)로 정함. 로드맵의 Phase 1 남은 일(CD · 앱 홈 진입)보다 Phase 2 백엔드를 먼저 함 | 배포는 기능과 실제 소셜 로그인이 생긴 뒤가 비용 · 노력 면에서 낫고, 앱은 기록 API가 있어야 홈에 보여줄 것이 생김 |
| 2026-12-17 | 세 기록 테이블(`glucose_records` · `meal_records` · `exercise_records`) 모두에 `client_request_id`(UNIQUE(user_id, client_request_id)) · `version` · `recorded_at`을 둠 | ERD에는 `meal_records`의 `client_request_id`만 있으나, API 명세(멱등 키 · 시각 · 수정 충돌)는 모든 기록에 요구함 |
| 2026-12-17 | 공복 자동 제안의 "기상 후 첫 측정"은 "그날(사용자 타임존) 첫 혈당 기록"으로 판단. 실제 기상 시각은 쓰지 않음 | 서버가 기상 시각을 알 수 없음 |
| 2026-12-17 | 식사-혈당 페어링은 기록 요청 안에서 바로 계산하고, 다른 모듈에는 이벤트(`MealPaired`)로 알림 | API 예시가 혈당 저장 응답에 `pairedMealId`를 담음. 시스템 설계의 '이벤트로 페어링'과 다르지만 응답에 필요함 |
| 2026-12-17 | Phase 2의 식후 알림은 예약 · 재예약 · 취소 관리까지만. 실제 푸시 발송(FCM · 기기 토큰 · 스케줄러)은 공복 · 끼니 확인 알림 · 자동 빈도 조절과 함께 별도 이슈 묶음으로 | Firebase 설정이 필요하고, 발송 정책(방해 금지 · 하루 상한 · 우선순위)을 한꺼번에 다루는 편이 맞음 |
| 2026-12-17 | 식후 알림 시각(`postMealAlarmAt`)은 record가 계산(식사 시각 + user 공개 서비스의 식후 알림 시간)해 식사 응답에 담음 | notification이 record 이벤트를 구독하므로 record가 notification을 부르면 순환 의존. 계산하는 곳을 한 곳으로 (PR #10 리뷰) |
| 2026-12-17 | 식후 알림 상태는 record가 요청마다 최종 상태(페어링 결과 포함)를 한 번 계산해 `PostMealAlarmChanged`(식사 ID, 시각 또는 없음, 식사별 순번) 하나로 발행. notification은 이 이벤트만 구독하고 순번이 저장된 것 이하면 무시하며, 취소해도 식사별 순번 행은 남김. `MealUnpaired`는 두지 않음 | 식사 시각 수정 한 번에 `RecordUpdated`(재예약)와 `MealPaired`(취소)가 함께 나가면 비동기 처리 순서에 따라 최종 상태가 달라짐. 발행 순서는 처리 순서를 보장하지 않음 (PR #10 리뷰) |
| 2026-12-17 | 프로필은 사용자를 만들 때 기본값으로 같은 트랜잭션에서 함께 만들고, 기존 사용자는 Flyway V4에서 기본값으로 채움 | 프로필이 항상 있어서 8번 이후 타임존 · 알림 시간 조회에 "프로필 없음" 처리가 필요 없음 |
| 2026-12-17 | 프로필 기본값: 타임존 `Asia/Seoul`(`glucomate.profile.default-timezone`), 공복 80~130(`glucomate.target.fasting-default-min/max`), 식후 최소 없음 ~ 180(`glucomate.target.post-meal-default-max`), 식후 알림 120분(`glucomate.alarm.post-meal-minutes`) | 설정값 표 6절(의료 검토 대상)과 `alarm.post-meal-minutes`. 설정값 표의 식후 목표는 "~180"뿐이라 최소는 비워 둠. 타임존은 문서에 없어 국내 서비스 기준으로 정하고 앱이 온보딩 때 기기 타임존으로 바꿔 보냄 |
| 2026-12-17 | 식후 알림 시간의 허용 범위(90~150분)는 프로필 수정에서 막고, 페어링 키(`glucomate.pairing.after-min/max-minutes`)를 그대로 읽음. 12월 16일 결정의 "실제 제한은 알림 기능에서 구현"을 고침 | 값을 저장하는 곳이 프로필이라 저장할 때 막아야 잘못된 값이 남지 않음. 같은 키를 읽어 페어링 창을 바꾸면 알림 범위도 함께 바뀜 (키 값만 읽으므로 record 모듈에 의존하지 않음) |
| 2026-12-17 | 식후 알림 시간은 90~150 사이 정수 아무거나 허용. 1시간 30분 · 2시간 · 2시간 30분 같은 선택지는 앱 화면에서 | 선택지를 바꿀 때 서버를 고치지 않아도 됨 |
| 2026-12-17 | 목표 범위 값은 혈당 입력 범위(`glucomate.glucose.min/max-mg-dl` = 20~600) 안, 최소 < 최대. 수정은 최소 · 최대를 한 묶음(`{"min", "max"}`)으로 보냄 | 최소만 따로 보내면 "식후 최소 비우기"(null)를 "보내지 않음"과 구분할 수 없음 |
| 2026-12-17 | 타임존은 IANA 지역 ID만 받고 `+09:00` · `GMT+9` · `Etc/GMT-9`처럼 고정 오프셋인 값은 거부 (`ZoneId.normalized()`가 `ZoneOffset`이면 거부). 단 `UTC` · `Etc/UTC`는 명시적으로 허용 | Java는 `GMT+9`를 지역 ID로 받아들이지만 서머타임 규칙이 없어, 해외 사용자의 하루 경계가 철마다 어긋남. UTC는 기기에서 고른 실제 설정이라 거부하면 에뮬레이터 · 일부 기기에서 온보딩이 실패함 (PR #12 리뷰) |
| 2026-12-17 | 프로필 수정 400 응답에는 틀린 항목 목록(`errors`)을 아직 넣지 않음. 규칙(`ProfilePolicy.violations`)은 항목 이름을 돌려주므로 공통 예외에 필드 목록을 받는 생성자를 추가할 때 연결 | 7번 범위를 지키려고. 앱이 칸별 오류 표시가 필요해지면 추가 |
| 2026-12-17 | 프로필 기본값은 시작할 때 수정 API와 같은 규칙(`ProfilePolicy`)으로 확인하고, 위반이면 앱이 시작하지 않음 | 설정을 잘못 바꾸면(예: 알림 60분) 수정 API로는 저장할 수 없는 값이 새 사용자의 기본값이 됨 (PR #12 리뷰) |
| 2026-12-17 | Flyway V4의 기존 사용자 백필 값(`Asia/Seoul`, 80~130, ~180, 120분)은 적용 당시 값으로 고정. 나중에 `application.yml` 기본값을 바꿔도 V4는 고치지 않고, 기존 사용자 값을 바꾸려면 새 마이그레이션으로 | 적용된 마이그레이션은 바뀌면 안 됨 (Flyway 체크섬). 기본값 변경은 새 사용자에게만 적용 (PR #12 리뷰) |
| 2026-12-17 | 설정값 표의 범위 키 `target.fasting-default`("80 ~ 130") · `target.post-meal-default`("~ 180")는 설정 파일에서 `glucomate.target.fasting-default-min/max`, `post-meal-default-max`로 나눔 | 설정 파일에서 값 하나씩 읽으려고. 나머지 키(`glucose.*`, `alarm.post-meal-minutes`)는 설정값 표와 같음 |
| 2026-12-17 | 항목별 에러는 공통 예외(`GlucomateException`)에 `FieldViolation(field, code)` 목록으로 담고 에러 처리기가 `errors`로 내려줌. 로그에는 항목 이름만 남김. 7번 프로필 수정 400에도 연결 (항목 코드는 `VALIDATION_FAILED`) | 숫자 기준을 설정 키로 둬야 해서 `@Min(20)` 같은 검증 애너테이션을 쓸 수 없음. 필수 항목(`@NotNull`)만 애너테이션으로 |
| 2026-12-17 | `HEALTH_CONSENT_REVOKED`는 record 모듈의 `RecordErrorCode`에 둠. 동의 상태는 user 공개 서비스 `isHealthConsentActive`(민감정보 동의의 최신 행이 동의인지)로만 확인 | 기록 API가 던지는 코드. `ConsentService`는 user 모듈 내부 |
| 2026-12-17 | 새 설정 키 `glucomate.record.future-tolerance`(5m, 미래 시각 허용). 설정값 표의 `record.memo-max-length` · `safety.low-threshold` · `safety.high-threshold`는 그대로 씀 | 미래 5분은 API 명세 '시각'에만 있고 설정값 표에 키가 없음 |
| 2026-12-17 | 메모 길이는 코드 포인트로 셈 (이모지 1자) | PostgreSQL `varchar(200)`의 길이와 맞춤. Java `length()`는 이모지를 2로 셈 |
| 2026-12-17 | `glucose_records.value_mg_dl`은 ERD대로 `SMALLINT` + `CHECK 20~600` (엔티티는 `@JdbcTypeCode(SMALLINT)`). CHECK는 마지막 방어선이라 설정 키와 따로 고정 | 설정 키(`glucomate.glucose.*`)를 바꾸면 CHECK도 새 마이그레이션으로 바꿔야 함 |
| 2026-12-17 | 멱등 "같은 내용" = 수치 · 측정 시각 · 구분 · 메모 · `recordedAt`. 시각은 순간(UTC, 마이크로초)으로 비교하고, 재전송에 `recordedAt`이 없으면 비교하지 않음 | `recordedAt`이 없으면 처음 받은 서버 시각을 저장하므로 재전송마다 달라짐. DB가 마이크로초까지 저장해 나노초 요청은 맞춰서 저장 · 비교 |
| 2026-12-17 | 동시 같은 요청은 저장을 바로 반영(`saveAndFlush`)해 유니크 위반을 이벤트 발행 전에 알고, 새 트랜잭션에서 다시 판단 (6번 동시 첫 로그인과 같은 방식) | 실패한 트랜잭션은 롤백 예정이라 다시 쓸 수 없음. 이벤트가 두 번 나가지 않음 |
| 2026-12-17 | `GlucoseRecorded`에는 혈당 수치를 담지 않음 (기록 ID · 사용자 · 측정 시각 · 구분) | 보상(reward)이 수치에 따라 달라지는 코드를 구조적으로 막음. 수치가 필요한 인사이트는 record 공개 서비스로 조회 |
| 2026-12-17 | 이벤트 발행 확인은 통합 테스트에서 Spring `@RecordApplicationEvents`로. Modulith `Scenario`는 모듈 이벤트 흐름(14번)에서 | `Scenario`는 모듈 하나만 띄우는 테스트용이라 로그인 · 동의를 거치는 통합 테스트에 맞지 않음 |
| 2026-12-17 | 동시 혈당 기록 요청의 재시도는 위반한 제약 이름이 멱등 키 제약(`uq_glucose_records_client_request`)일 때만. 6번 `AuthService`의 같은 패턴은 그대로 둠 | 다른 제약 위반은 다시 시도해도 같아 불필요한 재시도. 로그인 쪽은 그 PR 범위 밖이라 필요할 때 맞춤 (PR #14 리뷰) |
| 2026-12-17 | 순수 도메인의 입력 위반은 enum(`GlucoseRule`)으로 돌려주고, 서비스가 `switch`로 API 에러 코드에 연결 | 문자열 + `valueOf`는 이름이 어긋나면 400 대신 500. `switch`는 연결을 빠뜨리면 컴파일되지 않음 (PR #14 리뷰) |
| 2026-12-18 | 탄수화물은 g와 레벨 중 최대 하나. 둘 다 보내면 400(항목 `carbsG`), 둘 다 비우는 건 허용. DB에도 CHECK로 막음 | 명세가 "g **또는** 레벨"이고, 레벨 기준(몇 g부터 '많음')이 설정값 표 미결 항목이라 둘 다 받으면 어긋날 수 있음. 빠른 기록을 위해 비우는 건 허용 |
| 2026-12-18 | 가정값 설정 키 추가: `glucomate.meal.menu-max-length`(100), `glucomate.meal.carbs-max-g`(0~500), `glucomate.exercise.duration-min/max-minutes`(1/600). V6의 CHECK · `varchar(100)`은 키와 따로 고정 | 설정값 표에 없는 값. 바꾸면 새 마이그레이션도 필요 |
| 2026-12-18 | 메뉴 길이 · 탄수화물 · 운동 시간 위반은 `VALIDATION_FAILED`(항목별), 미래 시각만 `RECORDED_AT_IN_FUTURE` | API 명세 에러 코드 목록에 전용 코드가 없음 |
| 2026-12-18 | 식사 `source`를 보내지 않으면 `APP`. 멱등 비교도 `APP`으로 맞춘 뒤 비교 | API 명세의 앱 요청 예시에 `source`가 없음 |
| 2026-12-18 | `missionId`(Phase 3) · `notificationId`(알림 이슈 묶음)는 9번에서 받지 않음 (모르는 항목은 무시) | 연결할 모듈이 아직 없음 |
| 2026-12-18 | 식사 · 운동 응답은 저장한 값 전체(+ 식사는 `postMealAlarmAt`), 시각은 UTC | API 예시는 `id` · `postMealAlarmAt`만 있으나 오프라인 동기화에서 앱이 결과를 그대로 쓰고, 혈당 API와 맞춤 |
| 2026-12-18 | 식후 알림 시각은 식사 시각 + 프로필 알림 시간이 지금보다 뒤일 때만. 같은 시각이면 알림 없음. 간식도 계산하고, 끼니별 발송 여부는 알림 이슈 묶음에서 | 명세 "새 알림 시각이 이미 지났으면 보내지 않음". 간식 제외 규칙이 문서에 없음 |
| 2026-12-18 | `meal_records`에 지금의 식후 알림 시각(`post_meal_alarm_at`)과 순번(`post_meal_alarm_seq`)을 저장. 처음 저장 때 알림이 있으면 순번 1 + `PostMealAlarmChanged`, 없으면 순번 0이고 이벤트 없음 | 다시 보낸 요청에 처음과 같은 `postMealAlarmAt`을 돌려주고(그사이 알림 시간을 바꿔도), 10번 수정 · 삭제에서 지금 상태와 비교하려면 저장된 값이 필요 |
| 2026-12-18 | 운동 미래 시각은 시작 시각만 검사 (끝나는 시각이 미래여도 허용) | 운동을 시작하면서 "60분 걷기"로 기록하는 경우를 막지 않음 |
| 2026-12-18 | `MealRecorded`는 메뉴 · 탄수화물 없이(끼니 · 식사 시각 · source), `ExerciseRecorded`는 종류 · 강도 없이(시작 시각 · 운동 시간) | 받는 쪽(보상 등)이 무엇을 먹었는지에 따라 달라지지 않게. 운동 시간은 식후 운동 판정(I-03 · M-02)에 필요 |
| 2026-12-18 | 이벤트의 끼니 · source는 enum이 아니라 문자열 | enum은 record 내부 패키지라 다른 모듈이 쓰면 모듈 경계 위반 (`GlucoseRecorded.context`와 같음) |
| 2026-12-18 | 멱등 생성 흐름(기존 기록 비교 · 멱등 키 제약일 때만 새 트랜잭션으로 재판단)을 `IdempotentCreator`로 모음 | 혈당 · 식사 · 운동 세 서비스에 같은 코드가 반복됨 |
| 2026-12-18 | 통합 테스트의 PostgreSQL 컨테이너는 JVM 하나에 하나를 모든 컨텍스트가 공유 (`@Bean(destroyMethod = "")`, 정리는 Ryuk) | 컨텍스트마다 컨테이너를 띄우니 전체 테스트 중 20개 넘게 동시에 떠 로컬 Docker Desktop이 멈춤. 공유 후 최대 1개 |
| 2026-12-18 | 식사 재전송에서 `source`가 없으면 비교하지 않음 (`recordedAt`과 같은 규칙). `APP` 기본값은 저장할 때만 채움 | 알림 버튼(`NOTIFICATION`)으로 저장한 기록을 `source` 없이 다시 보내면, 서버가 채운 기본값 때문에 409가 났음 (PR #16 리뷰) |
| 2026-12-18 | 식사 재전송에서는 프로필 조회 · 식후 알림 시각 계산을 하지 않음 | 다시 보낸 요청은 저장된 알림 시각을 돌려주므로 계산 결과를 쓰지 않음 (PR #16 리뷰) |
| 2026-12-18 | 입력 범위 설정값(혈당 · 메모 · 메뉴 · 탄수화물 · 운동 시간)이 DB(V5 · V6) CHECK · 길이를 벗어나면 앱이 시작하지 않음. DB 범위는 `RecordConfig` 상수로 두고 마이그레이션을 바꿀 때 함께 바꿈 | 설정만 올리고 마이그레이션을 빠뜨리면 검증은 통과하고 저장에서 500이 남 (PR #16 리뷰) |
| 2026-12-18 | 기록 목록(`GET /glucose-records` · `/meal-records` · `/exercise-records`)은 API 명세 공통 규칙대로 커서 페이지네이션. `from` · `to`(오프셋 포함 시각, 필수, from 포함 · to 제외) + `cursor` · `size`. 기간 길이 상한은 없음 | 사용자 결정 (#17). 페이지로 나눠 읽으므로 기간 상한이 필요 없음. 날짜 단위 · 타임존 계산은 13번 타임라인이 맡음 |
| 2026-12-18 | 목록은 기록의 시각(측정 · 식사 · 운동 시작) 내림차순, 같으면 ID 내림차순. 커서는 마지막 항목의 (시각, ID)를 base64url로 담은 값(키셋 페이지). 응답은 `{items, nextCursor}`, 마지막 페이지면 `nextCursor: null`. 형식이 틀린 커서는 400(항목 `cursor`) | 오프셋 방식은 페이지 사이에 새 기록이 생기면 겹치거나 빠짐. 커서 내용은 본인 기록의 시각 · ID뿐이라 감추지 않음 |
| 2026-12-18 | 가정값 설정 키 `glucomate.record.page-default-size`(20) · `page-max-size`(100). size 0 · 101은 400 | API 명세 예시 `size=20`. 최대는 설정값 표에 없음 |
| 2026-12-18 | PATCH 본문은 수정 가능한 항목 전체 + `version` (보내지 않은 선택 항목은 비움). `source` · `clientRequestId` · `recordedAt`은 수정 불가 | "메모 비우기(null)"와 "안 보냄"을 구분하지 않아도 됨. 앱은 기록 전체를 이미 가짐 |
| 2026-12-18 | 수정 확인 순서: 기록 있음(404) → 동의(403) → version(409) → 입력 규칙(400). 동의를 철회했어도 남의 기록 · 없는 기록은 404 (PR #18 리뷰). version 확인을 함께 통과한 동시 수정은 JPA `@Version` 갱신 실패를 409 `RECORD_VERSION_CONFLICT`로 바꿈 | 옛 version이면 입력이 맞아도 저장할 수 없으므로 먼저 알려 앱이 최신 값을 다시 불러오게 함 |
| 2026-12-18 | 바뀐 것이 없는 수정은 200, version 그대로, 이벤트 없음 | 다시 저장할 이유가 없고, 받는 쪽(인사이트 재계산 등)이 헛일을 하지 않음 |
| 2026-12-18 | 민감정보 동의를 철회한 뒤에는 수정만 403 `HEALTH_CONSENT_REVOKED`, 조회 · 삭제는 허용 | 수정은 건강정보를 새로 받는 것. 열람 · 삭제는 정보주체 권리 |
| 2026-12-18 | 삭제는 soft delete(`deleted_at`), `version`을 받지 않음. 남의 기록 · 없는 기록 · 이미 삭제한 기록의 조회 · 수정 · 삭제는 모두 404. 수정과 동시에 삭제해 version 갱신이 겹치면 늦은 쪽이 409 | 삭제는 온라인에서만 하므로 충돌 처리를 단순하게. 앱은 삭제의 404를 완료로 처리 |
| 2026-12-18 | 삭제한 기록의 `clientRequestId`로 다시 POST하면 되살리지 않고 404 | 200으로 돌려주면 앱이 지운 기록을 다시 표시함. 새로 저장하면 멱등 키 유니크 제약에 걸림 |
| 2026-12-18 | `RecordUpdated` · `RecordDeleted`는 기록 종류(문자열 `GLUCOSE` · `MEAL` · `EXERCISE`) · ID · 사용자만 담음 | 수치 · 메뉴로 보상이 달라지는 코드를 구조적으로 막음 (`GlucoseRecorded`와 같음) |
| 2026-12-18 | 식사 수정에서 식사 시각이 바뀔 때만 지금의 프로필 알림 시간으로 알림 시각을 다시 계산. 알림 시각이 바뀌었을 때만 순번 +1 + `PostMealAlarmChanged`. 식사 삭제는 알림이 있었을 때만 순번 +1 + 알림 없음 이벤트 | 메뉴만 고쳤는데 그사이 바꾼 알림 시간이 적용되면 사용자가 예상하지 못한 재예약이 생김. 페어링에 따른 알림 상태는 12번 |
| 2026-12-18 | 공복 자동 제안은 `GET /glucose-records/fasting-suggestion?measuredAt=` → `{"suggested": boolean}`로 앱에 줌. API 명세에 없는 엔드포인트를 추가 | 규칙(그날 첫 기록 · 마지막 식사 후 8시간)을 서버 한 곳에만 둠. 앱이 계산하면 규칙이 두 곳에 생김 (#19) |
| 2026-12-18 | 공복 자동 제안에서 측정 시각 또는 그 전의 식사가 없으면(식사 기록 없음 포함) 제안하지 않음. 측정 시각보다 늦은 식사는 무시하고, 같은 시각 식사는 경과 0분. "그날 첫 기록"은 같은 날(사용자 타임존) 측정 시각보다 이른 혈당 기록이 없는 것 | 식사를 적지 않는 사용자가 오후 첫 측정까지 공복으로 제안받지 않게 함 (#19) |
| 2026-12-18 | 그날의 공복 값은 측정 시각이 같으면 먼저 저장한 기록(ID가 작은 것) | 같은 입력에 늘 같은 결과 (#19) |
| 2026-12-18 | 일별 공복 조회 `from` · `to`는 날짜(사용자 타임존), 둘 다 포함. `to < from`이면 400, 기간 상한 92일(`glucomate.fasting.query-max-days`, 가정값, 설정값 표에 없음). 둘 다 errors 항목은 `to`, 코드는 `VALIDATION_FAILED` | 페이지가 없어 상한이 필요. 월간 차트와 진료용 3개월을 한 번에 (#19) |
| 2026-12-18 | 일별 공복 응답 `{days: [{date, recordId, valueMgDl, measuredAt}], averageMgDl, inRangePercent, target: {min, max}}`. 공복 기록이 없는 날은 뺌. 평균은 mg/dL 정수, 범위 안 비율은 0~100 정수(목표 최소 · 최대 포함), 둘 다 반올림(0.5 올림). 기록이 없으면 둘 다 `null` | 혈당 단위가 정수. 차트가 빈 날을 처리 (#19) |
| 2026-12-18 | 범위 안 비율은 지금 프로필의 공복 목표로 계산 (목표 이력은 저장하지 않음). 민감정보 동의를 철회해도 공복 조회 · 제안 조회는 허용 | 이력이 필요해지면 그때 추가. 열람은 정보주체 권리 (#19) |
