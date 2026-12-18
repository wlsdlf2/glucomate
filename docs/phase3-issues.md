# Phase 3 작업 목록

GitHub 이슈로 하나씩 옮겨서 진행한다. 순서대로 하되, 각 이슈는 PR 하나로 닫는다. 번호는 Phase 2에서 이어 붙인다.

로드맵(노션 8번)의 Phase 3: 인사이트 계산 · 이벤트 · 비동기 작업, 즐겨찾기 메뉴. **완료 기준: 기록이 쌓이면 인사이트가 생기고, 기록을 고치거나 지우면 다시 계산된다.**

원래 표는 I-01 ~ I-05지만, 2026-12-15 결정으로 MVP에 들어온 I-06 · I-07(공복)도 같은 계산 틀이라 이번에 함께 만든다 (디자인 인사이트 목록에도 있음).

## 15. 즐겨찾기 메뉴 (record)
- Flyway로 `favorite_menus` (`user_id`, `name_key` 정규화 이름, `display_name`, UNIQUE(user_id, name_key))
- 식사 생성 · 수정 때 메뉴가 있으면 정규화 이름으로 찾거나 만들어 `meal_records.favorite_menu_id`에 연결 (메뉴를 지우면 연결도 끊음)
- 정규화: 앞뒤 공백 제거, 모든 공백 제거, 영문 소문자 ("제육 덮밥" = "제육덮밥")
- `GET /favorite-menus`: 지워지지 않은 식사에서 많이 먹은 순(같으면 최근 순) 최대 20개, `{id, name, count, lastEatenAt}`
- **완료 기준**: 띄어쓰기만 다른 메뉴가 같은 즐겨찾기로 묶이고, 식사를 지우면 횟수가 줄어든다

## 16. 인사이트 입력 공개 서비스 (record)
- record 모듈 공개 서비스 `RecordReadService.insightInput(userId, from, to)`: 기간 안의 식사-혈당 짝(끼니 · 식사 시각 · 탄수 정도 · 탄수 g · 즐겨찾기 메뉴 · 식전 · 식후 · 상승폭 · 식후 운동), 혈당 측정(시각 · 값 · 구분), 일별 공복 값
- insight는 이 서비스만 쓴다 (record의 리포지토리 · 엔티티 직접 사용 금지)
- **완료 기준**: 지운 기록은 빠지고, 기간 경계(포함 · 제외)가 맞다

## 17. 인사이트 계산 규칙 (insight, 순수 도메인, TDD)
- I-01 ~ I-07 계산기. 기간 · 최소 표본은 `glucomate.insight.*` 설정 키 (설정값 표 2절)
- 상승폭 평균은 식전 · 식후가 모두 있는 짝만 쓴다 (디자인: "식전·식후 혈당이 모두 있는 식사 N건 기준")
- 비교형(I-01 · I-02)은 최소 표본을 넘은 그룹이 2개 이상일 때만 만든다
- 경계는 설정값 표 '테스트 경계' 열 (예: I-01 구간당 4건 생성 안 함 · 5건 생성, 30일 전 포함 · 31일 전 제외)
- 최소 표본은 설정값 표의 키 그대로 (`insight.min-samples.carb-bucket` · `meal-type` · `exercise-group` · `menu` · `out-of-range` · `fasting-period` · `dinner-fasting`)
- 설정값 표에 없는 새 키(탄수 구간 g, I-05 시간대 시작 시각, I-07 저녁 기준 시각)도 `glucomate.insight.*`로 두고 경계 테스트 (예: 05:59 새벽 · 06:00 오전, 44g 적게 · 45g 보통, I-07 그룹당 3건 생성 안 함 · 4건 생성)
- 문구는 관찰 표현만 ("~ 뒤 혈당이 가장 많이 올랐어요"), 금지어 없음
- **완료 기준**: 유형별 최소 조건 경계 테스트 통과

## 18. 인사이트 저장 · 재계산 (insight)
- Flyway로 `insights` (ERD), `insight_recompute_requests` (사용자당 한 줄: `user_id` PK, 첫 요청 시각 `requested_at`, 마지막 요청 시각 `last_requested_at`)
- record 이벤트(`GlucoseRecorded` · `MealRecorded` · `ExerciseRecorded` · `RecordUpdated` · `RecordDeleted` · `MealPaired`) → 재계산 요청 등록(사용자 단위 멱등)
- 주기 작업(`insight.recompute-poll-seconds`, 10초)이 **첫 요청** 후 30초(`insight.recompute-debounce-seconds`)가 지난 사용자만 계산 (`FOR UPDATE SKIP LOCKED`로 서버가 여러 대여도 한 번). 요청 줄은 첫 요청 시각(`requested_at`)을 유지해서 기록이 계속 들어와도 계산이 밀리지 않고, 마지막 요청 시각(`last_requested_at`)은 요청마다 갱신한다. 계산을 마치면 계산을 시작할 때 읽은 `last_requested_at`과 지금 값이 같을 때만 줄을 지운다. 다르면(계산 중에 새 요청) 줄을 남기고 `requested_at`을 그 새 요청 시각으로 옮겨 다음 차례에 다시 계산
- 하루 1회 전체 재계산(`insight.full-recompute-cron`, 사용자 시각과 무관하게 UTC 19:00 = 서울 04:00): 최근 30일 기록이 있거나 활성 인사이트가 있는 사용자마다 요청 줄을 등록만 한다 (기록이 30일 밖으로 밀려난 사용자의 인사이트도 비활성되게) (`ON CONFLICT DO NOTHING`). 서버가 여러 대라 여러 번 돌아도 요청은 사용자당 한 줄이라 계산은 한 번
- 결과가 바뀐 것만 저장하고 `InsightUpdated` 발행, 조건이 깨진 인사이트는 비활성
- **완료 기준**: 30초 안 두 번 요청 → 계산 1회, 계산 중에 들어온 요청 → 다시 계산, 기록을 지워 조건이 깨지면 인사이트가 사라짐, 기록이 30일 밖으로 밀려나면 전체 재계산에서 인사이트가 사라짐

## 19. 인사이트 API (insight)
- `GET /insights`: 활성 인사이트 목록 (유형, 제목, 한 줄 요약, 표본 수, 기간, 새로 생김 여부)
- `GET /insights/{id}`: 상세 (그룹별 평균 · 표본 수 = 차트 데이터). 남의 것은 404
- `GET /insights/progress`: 아직 없는 유형별로 열리기까지 남은 기록 수 (I-04는 가장 많이 먹은 메뉴와 횟수)
- **완료 기준**: 남의 인사이트 404, 진행도가 최소 조건과 맞다

## 20. 앱 인사이트 탭 (app)
- S10 인사이트 목록 · 상세 (디자인 `Insight-List` · `Insight`), 잠긴 유형은 진행도, 고지 문구
- 홈의 인사이트 진행도
- '이걸로 실험해볼까요?'는 미션(Phase 4) 전까지 숨김

## 21. 앱 식사 적기 즐겨찾기 (app)
- 식사 적기 메뉴 칸 아래 자주 먹는 메뉴 칩 (`GET /favorite-menus`), 누르면 메뉴 칸에 채움

## Phase 3에서 뺀 것
- AI 문구 다듬기: Phase 4 (미션 문구와 함께)
- 새 인사이트 알림: Phase 4 알림 발송 묶음
