# Phase 4 작업 목록

GitHub 이슈로 하나씩 옮겨서 진행한다. 묶음 순서대로 하고, 각 이슈는 PR 하나로 닫는다. 번호는 오프라인 큐(22~25)에서 이어 붙인다.

로드맵(`docs/roadmap.md`)의 Phase 4: 미션 생성 · 진행 · 판정, AI 문구, 별사탕 보상 · 상점 · 방 꾸미기, 화면 테마, 복약 체크, 알림 발송 묶음. 6~7주 분량이라 묶음으로 나누고, 서버와 화면을 묶음마다 번갈아 만든다.

| 묶음 | 내용 | 이슈 |
| --- | --- | --- |
| 4-1 | 별사탕 보상 (서버) | 26 ~ 28 |
| 4-2 | 별사탕 토스트 · 잔액 (앱) | 29 |
| 4-3 | 상점 · 방 꾸미기 (서버 · 앱) | 30 · 31 |
| 4-4 | 화면 테마 (서버 · 앱) | 32 |
| 4-5 | 한 주 실험(미션) 규칙 · 진행 · 판정 · AI 문구 · 화면 | 33 ~ 37 |
| 4-6 | 복약 체크 (서버 · 앱) | 38 · 39 |
| 4-7 | 알림 발송 (기기 토큰 · FCM · 스케줄러 · 빈도) | 40 ~ 43 |
| 4-8 | 남은 온보딩 (기본 정보 · 생활 시간 · 알림 · 테마) | 44 ~ 45 |

보상을 맨 앞에 두는 이유: 복약 · 미션 · 온보딩이 모두 별사탕을 주므로, 지급 규칙과 원장이 먼저 있어야 이후 묶음이 이벤트만 보내면 된다.

## 4-1 별사탕 보상 (서버)

### 26. 별사탕 지급 규칙 (reward, 순수 도메인, TDD)
- 기능 명세 F-11 '지급 표 · 지급 규칙', 설정값 표 5절. 값은 모두 `glucomate.reward.*` 설정 키
- 입력: 행동 종류(공복 기록 · 식사 기록 · 짝 완성 · 운동 기록 · 복약 체크 · 실험 하루 · 실험 결과 · 주간 목표 · 시작 선물), 행동 시각(측정 · 식사 시각), 기기 입력 시각(`recordedAt`), 서버 수신 시각, 그날 이미 받은 지급 이력, 종류별 상한에 필요한 사용자 값(짝 완성 대상 끼니 수)
- 규칙
  - 종류별 하루 상한: 공복 1회, 식사 끼니당 1회(간식 0개), 짝 완성은 대상 끼니 수까지, 운동 1회, 실험 하루 1회
  - 하루 총 상한 15개, 남은 만큼만 (14개면 +2 → 1개). 실험 결과 · 주간 목표 · 시작 선물은 상한 밖
  - 몰아 적기: 행동 시각이 `recordedAt`보다 24시간 넘게 이르면 0개 (23시간 59분 지급 · 24시간 1분 없음)
  - 기기 시계 조작 방지: `recordedAt`이 서버 수신 시각보다 7일 넘게 이르면 0개 (API 명세 '오프라인 동기화 규칙')
  - **혈당 수치는 입력에 없다** (수치에 따라 보상이 달라질 수 없게)
- 하루(`local_date`)는 행동 시각의 사용자 현지 날짜
- **완료 기준**: 설정값 표 '테스트 경계' 열의 경계(두 번째 공복 0개, 같은 끼니 두 번째 0개, '하루 1~2회' 사용자 짝 1끼니분, 14개일 때 +2 → 1개, 15개일 때 0개, 23:59 · 24:01) 통과

### 27. 지갑 · 원장 · 기록 이벤트로 지급 (reward)
- Flyway로 `user_wallets`, `reward_ledger` (ERD). 원장은 추가만, `UNIQUE(user_id, idempotency_key)`, 잔액은 원장 합의 캐시(`CHECK balance >= 0`)
- record 이벤트(`GlucoseRecorded` 공복 · `MealRecorded` · `MealPaired` · `ExerciseRecorded`)를 받아 지급. 멱등 키 `FASTING:{기록 id}` · `MEAL:{id}` · `PAIR:{식사 id}` · `EXERCISE:{id}` (이벤트가 두 번 와도 한 번)
- 이벤트에 `recordedAt` · 수신 시각(`createdAt`)을 더한다 (record 모듈, 몰아 적기 판정용)
- 수정 · 삭제는 지급 · 회수 없음. 삭제한 뒤 다시 적어도 상한은 지급 이력 기준
- reward는 기록 · 복약 · 미션 모듈을 호출하지 않고 이벤트만 구독한다. 사용자 타임존 · 측정 빈도는 user 공개 서비스로 읽는다 (시스템 설계 '다른 모듈을 호출하지 않음'과 다름: 모든 모듈이 기대는 기반 모듈이라 순환이 없고, 설계의 `RewardPolicy`도 측정 빈도를 입력으로 받음. 결정 기록)
- 짝 완성 대상 끼니 수: user 프로필의 측정 빈도(`measure_frequency`, ERD). '하루 3회 이상' · 'CGM'은 3끼니, 나머지는 1끼니. 프로필에 아직 없으므로 컬럼을 추가하고 기본값은 `DAILY_1_2` (온보딩 묶음 44에서 입력)
- **완료 기준**: 같은 이벤트 두 번 → 원장 1줄, 동시에 여러 지급이 와도 하루 상한을 넘지 않음(사용자 단위 잠금), 잔액 = 원장 합

### 28. 별사탕 API · 시작 선물 · 주간 목표 (reward)
- `GET /wallet`: 잔액, 오늘 받은 수 · 하루 상한, 최근 지급 (API 명세)
- `GET /reward-ledger?cursor=`: 내역 (최근 순, 커서)
- 시작 선물 +10: 필수 동의를 마치면 한 번 (`WELCOME`). 온보딩 나머지는 묶음 44에서 만들고, 지금은 동의 완료를 온보딩 완료로 본다
- 주간 목표 +5: 한 주(사용자 현지 월~일)에 기록한 날이 `reward.weekly-goal-days`(3일) 이상이면 그 주에 한 번 (`WEEKLY:2026-W51`). 시스템 설계의 '주 1회 배치' 대신 세 번째 날의 기록에서 바로 지급 (타임존별 주간 배치가 필요 없고 바로 보여 줄 수 있음, 결정 기록)
- 하루 1회 원장 합 = 잔액 확인, 다르면 원장 기준으로 보정하고 경고 로그 (사용자 id만)
- **완료 기준**: 기록 직후 `GET /wallet`의 `recent`에 그 기록의 지급이 보임, 주간 목표 2일 · 3일 경계

## 4-2 별사탕 토스트 · 잔액 (앱)

### 29. 별사탕 토스트 · 잔액
- 기록 저장 직후 `GET /wallet`의 `recent`에서 그 기록의 지급을 찾아 토스트 ("별사탕 +2"), 없으면 생략. 오프라인으로 저장한 기록은 토스트 없음
- 상한에 닿았으면 "오늘 별사탕은 다 모았어요"
- 홈 방 위에 잔액
- 디자인의 고정 "별사탕 +2" 표시는 실제 지급으로 바꾼다

## 4-3 상점 · 방 꾸미기

### 30. 상점 · 구매 · 배치 (서버)
- Flyway로 `room_items`(시드), `user_items`, `room_placements`
- `GET /shop/items`, `POST /shop/purchases`(멱등, 잔액 부족 · 이미 보유 · 판매 중 아님), `GET /room`, `PUT · DELETE /room/placements/{slot}`
- **완료 기준**: 잔액 = 가격이면 구매 뒤 0, 같은 아이템 두 번 구매 불가, 보유하지 않은 아이템 배치 불가

### 31. 상점 · 방 화면 (앱)
- 디자인 `Shop` · `Room`. 아이템 그림은 디자인에 있는 것만 시드에 넣는다

## 4-4 화면 테마

### 32. 화면 테마
- 프로필 `theme`(SKY 기본 · PEACH · LAVENDER · MINT · LEMON), `PATCH /users/me/profile`
- 앱 마이 > 화면 테마 (이미 만든 테마 5종 토큰 사용)

## 4-5 한 주 실험(미션)

화면 문구는 '실험', 코드 · API는 mission. 기능 명세 F-06, 설정값 표 3절, ERD `user_missions` · `mission_attempts`, API 명세 '미션', 디자인 `Mission-Suggest` · `Mission-Progress` · `Mission`.

### 33. 실험 제안 · 진행 · 판정 규칙 (mission, 순수 도메인, TDD)
- 템플릿 M-01 ~ M-07은 코드의 enum (ERD의 `mission_templates` 표는 두지 않음: 판정 규칙이 코드라 표가 이름 목록뿐이 됨, 결정 기록)
- **제안** (`MissionSuggester`): 입력은 활성 인사이트(유형 · subjectKey · 그룹), 평소 측정 빈도, 진행 중 실험, 오늘 이미 만든 제안
  - 인사이트 → 템플릿: I-02 → M-01(가장 많이 오른 끼니), I-01 → M-01(끼니 구분 없음, I-02에서 M-01이 나오면 생략), I-03 → M-02, I-04 → M-03(가장 많이 오른 메뉴), I-05 → M-05(범위 밖 비율이 가장 높은 시간대), I-07 → M-07(저녁 시각 · 저녁 탄수 각각). I-06은 연결 템플릿 없음
  - 영향도 = 그 인사이트에서 가장 높은 그룹 값 − 가장 낮은 그룹 값(mg/dL, 그룹이 하나면 0). 상승폭 · 공복 차이(mg/dL) 인사이트를 영향도 순으로 먼저, 비율(%)인 I-05는 그 뒤, 기록 습관(M-04 · M-06)은 마지막에 채움. 측정 빈도가 '하루 3회 이상' · 'CGM'이면 M-04 먼저, 아니면 M-06 먼저
  - 하루(사용자 현지 날짜) 제안 최대 3개(`mission.max-suggestions-per-day`), 4번째는 만들지 않음. 진행 중이 2개(`mission.max-concurrent`)면 제안하지 않음. 진행 중이거나 오늘 이미 제안한 것(같은 템플릿 + 같은 대상)은 다시 제안하지 않음
  - 목표 횟수 3번(`mission.default-target-count`), 측정이 필요한 실험(M-04 · M-05 · M-06 · M-07)은 측정 빈도 '하루 1회 미만'이면 2번(새 키 `mission.low-frequency-target-count`)
- **기간**: 수락한 날(현지)이 1일째, 7일째까지 진행, 8일째 끝(`mission.default-days`)
- **하루 수행** (`MissionJudge`): 실험 기간 안의 기록으로 수행한 날(현지 날짜)을 계산. 하루에 여러 번 해도 1번
  - M-01: 이 실험에 넣은(`missionId`) 대상 끼니 식사, 탄수 정도가 시작 때 평소 정도(기준선 기간 그 끼니에서 가장 많이 적은 정도, 같으면 높은 쪽)보다 낮거나, '적게'이거나, 정도를 적지 않았음(사용자가 실험에 넣은 것을 믿음)
  - M-02: 대상 끼니(없으면 아침 · 점심 · 저녁) 식사 뒤 60분 안(포함, `mission.walk.after-meal-minutes`)에 시작한 운동
  - M-03: 이 실험에 넣은 식사의 메뉴가 대상 메뉴와 다름
  - M-04: 대상 끼니 식사에 식후 값이 연결됨(짝 완성)
  - M-05: 대상 시간대에 잰 혈당
  - M-06: 그날 공복 기록
  - M-07: 이 실험에 넣은 저녁이 기준 시각(`mission.early-dinner-cutoff-hour` 20) 전에 먹었거나(저녁 시각 실험) 탄수 '많이'가 아님(저녁 탄수 실험)
- **상태**: 제안 `SUGGESTED` → 수락하면 바로 `IN_PROGRESS`(ERD의 `ACCEPTED`는 저장하지 않음) → 수행한 날이 목표 횟수에 닿으면 `COMPLETED`, 기간이 끝났는데 못 닿으면 `FAILED`. 제안 · 진행 중에서 그만두면 `DISMISSED`. 지난날의 제안은 `EXPIRED`
  - 끝난 상태(`COMPLETED` · `FAILED`)는 되돌리지 않음: 끝난 뒤 기록을 지워 수행한 날이 목표 아래로 내려가도 `COMPLETED` 그대로
  - 결과 표본은 상태와 따로, 볼 때마다 기간 전체(7일째까지)의 기록으로 계산: 목표를 채운 뒤 남은 날에 한 것도 표본에 들어가고, 지운 기록은 빠짐
- **결과** (`MissionResultJudge`)
  - 상승폭 실험(M-01 · M-02 · M-03): 기준선 = 시작 전 30일(`mission.baseline-window-days`) 대상(끼니 · 메뉴)의 식전 · 식후가 모두 있는 짝 상승폭 평균, 결과 = 수행한 식사의 상승폭 평균
  - 공복 실험(M-07): 기준선 = 시작 전 30일 공복 평균, 결과 = 수행한 저녁 다음 날 공복 평균
  - 결과 표본에서 식후 · 공복 값이 저혈당 기준(`glucomate.safety.low-threshold`) 미만인 것은 뺌(`mission.low-excluded`)
  - 판정: 결과 · 기준선 중 하나라도 3건(`mission.result.min-samples`) 미만 → `NOT_ENOUGH_DATA`("아직 차이를 말하기 어려워요"), 차이 10(`mission.result.min-diff-mg-dl`) 미만 → `NO_CLEAR_DIFFERENCE`, 결과가 낮으면 `IMPROVED`, 높으면 `HIGHER`(API 명세에 없던 값: 더 오른 것도 솔직하게)
  - 기록 습관 실험(M-04 · M-05 · M-06)은 비교 없이 `HABIT`("7일 동안 3번 쟀어요")
- 문구는 질문형 템플릿(디자인 "저녁 밥을 반 공기로 줄이면 내 혈당은 어떨까?"), 결과 문구는 관찰 표현만. 판정 코드(`IMPROVED` 등)는 API 값일 뿐 화면에 그대로 쓰지 않고, 앱은 서버의 결과 문구를 보여 줌
- **완료 기준**: 설정값 표 '테스트 경계'(3번째 수락 거부는 35번, 4번째 제안 안 함, 7일째 진행 · 8일째 끝, 하루 1회 미만이면 낮춤, 시작 시점 경계, 2건 · 3건, 9 · 10, 60분 포함 · 61분 제외, 저혈당 값 제외) 통과

### 34. 실험 저장 · 진행 · 이벤트 (mission · record)
- Flyway: `user_missions`(ERD + 대상 `target_key` · `target_label` · 평소 탄수 `usual_carbs_level` · 기준선 표본 수 · 시작일 `start_date` · 제안한 날 `suggested_on` · 결과 확인 시각), `mission_attempts`(실험 · 날짜당 한 줄: 수행한 날, 근거 기록)
- record: 식사 기록 생성 · 수정에 `missionId`(선택). record는 mission을 부르지 않고 그대로 저장만 하고, mission이 자기 실험(사용자 · 진행 중 · 대상 끼니)인지 따져 아니면 무시
- record 공개 서비스에 실험 판정용 읽기(`missionInput`: 식사(`missionId` 포함) · 짝 · 혈당 · 공복 · 운동)
- 진행: 기록 이벤트(생성 · 수정 · 삭제 · 짝 완성)가 오면 그 사용자의 진행 중 실험을 기록으로 다시 계산(수정 · 삭제도 그대로 반영). 새로 수행한 날이면 `MissionDayPerformed` 발행 → reward가 `MISSION_DAY:{실험 id}:{날짜}`로 +3(하루 1회 · 상한 안)
- 기간이 끝난 실험은 조회할 때와 매시 작업(`mission.close-cron`)에서 `FAILED`로
- **완료 기준**: 식사 → 실험에 넣기 → 진행 반영 → 별사탕, 기록을 지우면 수행한 날에서 빠짐(별사탕은 회수하지 않음), 남의 실험 id를 넣은 식사는 무시

### 35. 실험 API (mission)
- `GET /missions?status=`(없으면 오늘 제안 · 진행 중 · 최근 끝난 것), 제안은 조회할 때 오늘 몫을 채움(인사이트 이벤트 구독 대신, 결정 기록)
- `GET /missions/{id}`(기간의 날짜별 수행 · 수행한 식사(날짜 · 메뉴 · 상승폭)), `POST /missions/{id}/accept`(진행 중 2개면 `409 MISSION_LIMIT_EXCEEDED`, 지난 제안 · 끝난 것은 `409 MISSION_INVALID_STATE`), `POST /missions/{id}/dismiss`, `POST /missions/{id}/retry`(끝난 실험을 같은 내용으로 한 주 더, 디자인 '한 주 더 해보기'), `GET /missions/{id}/result`
- `retry`도 진행 중이 2개면 `409 MISSION_LIMIT_EXCEEDED`. 하루 제안 수에는 세지 않음(제안이 아니라 사용자가 고른 것)
- 결과를 처음 본 끝난 실험(`COMPLETED` · `FAILED`)에 `MissionResultChecked` → reward `MISSION_RESULT:{id}` +10(상한 밖, 결과가 어떻든). 다시 봐도 이벤트는 처음 한 번만(결과 확인 시각 저장), 이벤트가 두 번 와도 멱등 키로 한 번만 지급
- 남의 실험은 404

### 36. AI 문구 다듬기 (Spring AI)
- 제안을 만들 때 템플릿 제목을 다듬음. 보내는 것은 대상 자리를 `{대상}`으로 비운 템플릿 문장뿐(혈당 수치 · 메모 · 메뉴 이름 · 시간대 · 사용자 식별자 없음). 다듬은 문장에 `{대상}`이 그대로 한 번 남아 있어야 하고, 그 뒤 서버가 끼니 · 메뉴 · 시간대 이름을 채움
- 실패 · 3초(`glucomate.ai.timeout`) 초과 · 금지어(예측, 치료, 개선 효과, 위험해요, 비정상, 약 용량 · 복용) 포함 · 숫자 포함 · `{대상}` 자리 없음 · 너무 긺이면 템플릿 문구
- 기본은 꺼짐(`glucomate.ai.enabled=false`): API 키가 생기면 켬

### 37. 실험 화면 (앱)
- 홈 실험 카드, 제안(`Mission-Suggest`: 이번 주에 해볼게요 · 다른 실험 보기 · 이번 주는 쉬게요), 진행(`Mission-Progress`: 요일별 체크 · 실험한 식사 · 그만두기), 결과(`Mission`: 평소 vs 실험 · 표본 적음 안내 · 한 주 더 · 다음 실험), 식사 적기의 '실험에 넣기'
- 진행 화면의 "실험한 두 날 받은 별사탕 +6"은 뺌(하루 상한 때문에 실험별로 정확히 셀 수 없음)

## 4-6 복약 체크

### 38. 복약 일정 · 체크 (서버, F-09)
- 표: `medication_schedules`(시점 `slot` · `custom_time` · 별칭 `labels varchar[]` · 주기 `repeat_type` DAILY/DAYS_OF_WEEK/WEEKLY · `days_of_week smallint[]`(1=월 ~ 7=일) · `active`), `medication_logs`(`schedule_id` · `user_id` · `scheduled_date` · `status` TAKEN/MISSED · `source` NOTIFICATION/HOME/MEAL_FLOW · `checked_at`, UNIQUE(schedule_id, scheduled_date))
- 사용 여부는 따로 저장하지 않고 **활성 일정이 있는지**로 봄(없으면 앱이 복약 화면 · 알림을 숨김, 결정 기록)
- 일정 규칙(순수 도메인): CUSTOM이면 시각 필수 · 다른 시점이면 시각 없음, DAILY는 요일 없음 · DAYS_OF_WEEK는 요일 1개 이상 · WEEKLY는 요일 정확히 1개, 별칭은 3개까지 · 각 20자까지(`glucomate.medication.max-labels`, `label-max-length`), 활성 일정은 8개까지(`max-schedules`). 그날 해당하는지(DAILY 매일, 나머지는 요일)
- 같은 시점(CUSTOM은 같은 시각)의 활성 일정은 하나. 같은 시점으로 다시 만들면 내용이 같으면 200 기존 일정, 다르면 `409 MEDICATION_SLOT_DUPLICATED`(생성 멱등을 시점으로, 결정 기록)
- `PATCH /medication-schedules/{id}`는 별칭 · 주기 · 요일 · 시각만(시점은 못 바꿈), `DELETE`는 비활성화(체크 기록 보존). 남의 일정 404
- `GET /medication-logs?date=`(없으면 오늘): 그날 해당하는 활성 일정마다 시점 · 시각 · 별칭 · 체크 상태(없으면 null) · 체크 시각
- `PUT /medication-logs` `{scheduleId, date, status, source}`: (일정, 날짜)로 upsert, 오늘(사용자 현지)이 아니면 `400 MEDICATION_DATE_NOT_EDITABLE`, 그날 해당하지 않는 일정이면 `400 MEDICATION_NOT_DUE`. 처음 체크한 때만 `MedicationChecked` → reward `MEDICATION:{일정 id}:{날짜}` +1(먹었어요 · 못 먹었어요 모두, 하루 복약 몫 = 그날 해당하는 일정 수). 상태를 바꿔도 다시 주지 않음
- reward의 하루 복약 몫은 medication 공개 서비스 `MedicationReadService.dueCountOn(userId, date)`
- 로그 · 예외 메시지에 별칭(약 이름)을 남기지 않음. 문구에 복용 지시 · 꾸짖는 표현 없음

### 39. 복약 화면 (앱, 디자인 `Medication`)
- 마이 › 복약 일정: 시점 고르기(칩) · 별칭(선택) · 매일/요일, 저장 · 삭제. 안내 "알림과 잠금 화면에는 약 이름이 나오지 않아요. 앱은 드셨는지만 적고, 복용 방법은 의료진·약사 안내를 따르세요."
- 홈 '오늘 할 일'에 오늘 해당하는 복약 시점 타일(먹었어요 · 못 먹었어요, 체크하면 완료와 시각). 일정이 없으면 숨김
- 식사 적기: 그 끼니의 식전 · 식후 복약 시점이 있고 아직 체크 안 했으면 "식후 약도 드셨어요?" 먹었어요 칩(저장할 때 `source: MEAL_FLOW`로 체크)
- 온보딩 4/6 화면은 4-8에서

## 4-7 알림 발송

### 40. 기기 토큰 · FCM 발송
- `device_tokens`(user_id · platform ANDROID/IOS · token UNIQUE · last_seen_at), `POST /device-tokens` `{platform, token}`: 같은 토큰이면 주인 · 시각을 갱신(기기를 다른 계정으로 로그인한 경우), 형식이 틀리면 `400 DEVICE_TOKEN_INVALID`. `DELETE /device-tokens/{token}`(로그아웃)
- `notification_logs`(ERD): type · meal_type · meal_record_id · schedule_id · status SCHEDULED/SENT/CANCELED/SKIPPED_BY_CAP · scheduled_at · sent_at · response · responded_at
- 발송 포트 `PushSender`: 기본은 가짜(`glucomate.push.provider=fake`, 보낸 것을 메모리에만 남기고 로그는 유형 · 알림 id만), `fcm`이면 FCM HTTP v1(`GOOGLE_APPLICATION_CREDENTIALS` 서비스 계정, `FCM_PROJECT_ID`). 키 발급은 사용자 몫
- FCM이 토큰을 모른다고 하면(UNREGISTERED · 404) 그 토큰을 지움
- `POST /notifications/{id}/responses` `{response}`(OPENED · ACTION_LOW · ACTION_MEDIUM · ACTION_HIGH · ACTION_TAKEN · ACTION_MISSED · ACTION_SKIPPED_MEAL): 첫 응답만 남김, 남의 알림 404
- 푸시 문구에 혈당 수치 · 약 이름 · 메모를 넣지 않음(제목 · 본문은 유형별 고정 문구 + 끼니 · 시점 이름). 데이터에 type · notificationId · mealType · mealRecordId · scheduleId

### 41. 공복 · 끼니 확인 · 식후 측정 · 복약 · 실험 알림 스케줄러
- 생활 시간은 프로필(`PATCH /users/me/profile`, API 명세): 기상 07:00 · 공복 측정 07:30 · 아침 08:00 · 점심 12:30 · 저녁 19:00 · 취침 23:00, 알림 대상 끼니(기본 저녁). 4-8 온보딩이 채움
- 10분마다(`alarm.scheduler-interval-minutes`) 기기 토큰이 있는 사용자마다 순수 규칙 `AlarmPlanner`로 지금 보낼 알림을 고름: 예정 시각이 지났고 지난 30분 안(`alarm.send-window-minutes`, 서버가 멈췄다 켜져도 오래된 알림을 몰아 보내지 않게)이며 오늘 같은 알림(유형 · 끼니 · 식사 · 일정)을 보낸 적 없는 것
  - 공복: 공복 측정 시각, 오늘 공복 기록이 없을 때
  - 끼니 확인: 대상 끼니 시각 + 60분(`alarm.meal-check-delay-minutes`), 오늘 그 끼니 기록이 없을 때
  - 식후 측정: 14번 예약(`post_meal_alarm_schedules.alarm_at`)
  - 복약: 오늘 해당하고 체크 안 한 시점마다. 기상 직후 = 기상 시각, 식전 = 끼니 시각 − 30분, 식후 = 그 끼니 기록 시각(없으면 끼니 시각) + 30분, 취침 전 = 취침 시각, 직접 시각
  - 실험: 진행 중 실험의 대상 끼니 시각 − 30분, 오늘 수행 전일 때(하루 1번)
- 방해 금지 22:00 ~ 08:00(`alarm.quiet-hours`): 공복 · 식후 측정 · 복약은 사용자가 정한 시각이라 보냄, 끼니 확인 · 실험은 건너뜀
- 하루 상한 4회(`alarm.daily-cap`, 복약은 세지 않고 상한을 넘어도 보냄). 같은 회차에 여럿이면 우선순위 복약 > 공복 · 식후 > 끼니 확인 > 실험, 넘친 것은 `SKIPPED_BY_CAP`으로 남김
- 유형별 켜기/끄기 `GET / PATCH /notification-settings`(기본 모두 켬, 복약은 일정이 있을 때만 의미)

### 42. 측정 빈도 맞춤 · 기록 공백 대응 · 자동 빈도 조절
- 측정 빈도 맞춤(기능 명세 표): 하루 1회 미만이면 공복 · 끼니 확인은 주 3회(월 · 수 · 금), 하루 3회 이상 · CGM은 끼니 확인 모든 끼니
- 기록 공백: 마지막 기록 후 3~7일은 하루 1번 가치 상기(평소 알림 대신), 8~28일은 주 1번, 29일 이상은 푸시 중단(`reengage.stage-days`)
- 자동 빈도 조절: 같은 유형(끼니 확인은 끼니별) 연속 5회 무응답이면 FULL → HALF(이틀에 한 번), 응답하면 한 단계씩 복구, 복약은 제외. `POST /notification-settings/reset-frequency`

### 43. 알림 받기 · 알림에서 바로 기록 (앱)
- Firebase 설정 파일이 생기기 전까지는 푸시 토큰 공급자를 비워 두고(토큰 없음 → 등록 안 함) 나머지 흐름(토큰 등록 · 알림 설정 화면 · 알림 탭 → 해당 화면)을 만듦

## 4-8 남은 온보딩

### 44. 남은 온보딩 서버 (프로필 항목 · 온보딩 완료)
- V21 `user_profiles`: `diabetes_type`(TYPE1 · TYPE2 · PRE · OTHER · NONE, null = 고르지 않음), `primary_measure`(FASTING · POST_MEAL, 하루 1회 미만일 때 주로 재는 쪽), `uses_medication`(null = 아직 답하지 않음), `onboarding_completed_at`. 끼니 시각은 null 허용(안 먹음)
- `PATCH /users/me/profile`에 `diabetesType` · `primaryMeasure` · `usesMedication` · `skippedMeals`(안 먹는 끼니, 그 끼니 시각을 비움. 다시 시각을 보내면 먹는 끼니)
- `GET /users/me`에 `onboardingCompleted`와 위 항목. `POST /users/me/onboarding`(완료, 멱등) → `OnboardingCompleted` 이벤트 → 시작 선물(지금은 필수 동의 완료 때 주던 것을 옮김, 같은 키라 이미 받은 사람은 다시 받지 않음)
- 알림: 안 먹는 끼니는 끼니 확인 · 실험 알림을 만들지 않고, 그 끼니 앞뒤 복약은 기본 끼니 시각(08:00 · 12:30 · 19:00)으로. 복약 알림은 `usesMedication` 답과 상관없이 활성 일정이 있으면 보냄(없다고 답한 뒤 일정을 만들 수 있음). 하루 1회 미만이면 `primaryMeasure`가 공복이면 식후 알림 없이, 식후면 공복 알림 없이(고르지 않았으면 둘 다 월 · 수 · 금)

### 45. 남은 온보딩 앱 (디자인 `Ob4` ~ `Ob8`)
- 세션에 `needsOnboarding`: 필수 동의 뒤 `onboardingCompleted`가 false면 온보딩으로
- 2/6 기본 정보(당뇨 유형 · 목표 범위), 3/6 측정 빈도 · 생활 시간(안 먹음, 하루 1회 미만이면 주로 재는 쪽), 4/6 "드시는 약이 있나요?"(있음 → 복약 일정 추가, 없음), 5/6 알림(요약 · 권한, 푸시 공급자가 없으면 건너뜀), 6/6 화면 테마 → 완료
- 마이에 '생활 시간' · '기본 정보' 줄 (온보딩과 같은 화면을 다시 씀)
