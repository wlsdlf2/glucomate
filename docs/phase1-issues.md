# Phase 1 작업 목록

GitHub 이슈로 하나씩 옮겨서 진행한다. 순서대로 하되, 각 이슈는 PR 하나로 닫는다.

## 1. 백엔드 프로젝트 뼈대
- Spring Boot 프로젝트를 `backend/`에 생성 (Gradle, Java LTS)
- 의존성: Web, Validation, Data JPA, PostgreSQL, Flyway, Spring Modulith, Actuator, Testcontainers, springdoc-openapi
- 최상위 패키지 아래 모듈 패키지 생성: common, auth, user, record, insight, mission, medication, reward, notification
- `docker-compose.yml`로 로컬 PostgreSQL
- **완료 기준**: 앱이 로컬에서 뜨고, Flyway 첫 마이그레이션이 실행되고, `/actuator/health`가 UP

## 2. 테스트 기반
- Testcontainers PostgreSQL 공통 설정 (`@ServiceConnection`)
- Spring Modulith 모듈 구조 검증 테스트 (`ApplicationModules.verify()`)
- 고정 `Clock`을 쓰는 테스트 지원 클래스
- **완료 기준**: `./gradlew test`가 통과하고, 모듈 경계를 어기면 테스트가 실패

## 3. CI
- GitHub Actions: PR마다 `backend/` 테스트 실행, JaCoCo 리포트
- `main` 브랜치 보호: CI 통과해야 머지
- **완료 기준**: PR에서 테스트 결과가 체크로 보임

## 4. 첫 TDD: 식사-혈당 페어링 규칙 (record 모듈, 순수 도메인)
- 식후 값: 식사 후 90~150분, 후보가 여럿이면 120분에 가장 가까운 값
- 식전 값: 식사 30분 전 ~ 식사 시각
- 아침 식전 값이 없으면 그날 공복 값 사용 (사이에 다른 식사가 없을 때)
- 상승폭 = 식후 − 식전 (식전 없으면 비움)
- 경계값: 89 · 90 · 150 · 151분, 31분 전 · 30분 전
- **완료 기준**: 설정값 표의 테스트 경계를 모두 테스트로 표현, 커밋이 test → feat → refactor 순서

## 5. 공통 에러 응답 · API 문서
- `ErrorResponse {code, message, traceId, errors}`와 전역 예외 처리
- 에러 코드 enum (API 명세의 목록)
- springdoc 설정, prod 프로필에서 비활성화
- **완료 기준**: 검증 실패 시 MockMvc 테스트에서 VALIDATION_FAILED 형식 확인

## 6. 인증 · 동의 (뼈대)
- 소셜 로그인은 인터페이스 뒤로 두고 가짜 구현으로 시작
- JWT Access(30분) · Refresh(14일, 회전, 재사용 감지)
- 동의 저장(이력은 행 추가), 만 14세 이상 확인 필수, 필수 동의 없으면 CONSENT_REQUIRED
- **완료 기준**: 로그인 → 동의 → 내 정보 조회가 통합 테스트로 동작
