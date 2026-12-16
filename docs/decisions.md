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
