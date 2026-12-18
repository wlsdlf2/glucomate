# 화면 디자인

디자인 캔버스(Claude 디자인 아티팩트)에서 그린 앱 화면을 개발 참고용으로 옮긴 폴더예요.

- 원본 캔버스: https://claude.ai/artifact/X2kTUBe3uD1esPEPwAfHwT (사용자 플로우 페이지)
- 디자인 시스템: https://claude.ai/artifact/FW4ighyohLRsD67A5rFiJh

## 들어 있는 것

| 경로 | 내용 |
| --- | --- |
| `png/` | 화면별 이미지 (390×844, 2배). 눈으로 볼 때 |
| `screens/` | 화면별 원본 마크업 (`.dc.html`). 정확한 색 · 크기 · 문구 · 간격을 확인할 때 |
| `tokens.json` | 색 · 글꼴 · 간격 · 모서리 토큰. 테마 5종(sky 기본, peach, lavender, mint, lemon) |
| `design-system.md` | 디자인 시스템 가이드 (원칙, 구성 요소, 말랑이 규칙, 말투) |

## 개발할 때 참고

- `.dc.html`은 디자인 캔버스 전용 형식이라 브라우저에서 그대로 열면 깨져요. `{{...}}`는 화면 상태에 따라 바뀌는 값, `<sc-for>`는 반복이에요. 화면 모양은 `png/`로 보고, 수치는 `screens/`의 인라인 style에서 읽으세요.
- Flutter 테마는 `tokens.json`의 색 토큰 이름을 그대로 써서 `ThemeExtension`으로 만들고, 테마 5종을 같은 구조로 정의해요.
- 글꼴: 제목 · 숫자 · 버튼 Do Hyeon, 본문 Noto Sans KR.
- 말랑이는 원본 윤곽(위는 둥근 돔, 아래는 평평)을 바꾸지 않아요. 몸 path: `M112 236 C108 186 136 150 175 150 C214 150 242 186 238 236 C238 248 220 252 175 252 C130 252 112 248 112 236 Z` (viewBox 기준 104 126 142 132). 터치 · 드래그 동작은 `Mallang-Proto.dc.html` 참고 (스프링 세기 170, 감쇠 10, 최대 늘어남 130px).
- 화면 문구 속 숫자(112, +62 등)는 예시값이에요.
- `png/`는 캔버스 런타임 대신 간단한 렌더러로 찍은 이미지라 캔버스와 미세하게 다를 수 있어요. 차이가 있으면 캔버스가 기준이에요.

## 화면 목록

| 화면 | 마크업 | 이미지 |
| --- | --- | --- |
| S01 소개 | `screens/Ob1-Intro.dc.html` | `png/Ob1-Intro.png` |
| S02 로그인 | `screens/Ob2-Login.dc.html` | `png/Ob2-Login.png` |
| S03 동의 | `screens/Ob3-Consent.dc.html` | `png/Ob3-Consent.png` |
| S04 기본 정보 | `screens/Ob4-Profile.dc.html` | `png/Ob4-Profile.png` |
| S04 측정 빈도 · 생활 시간 | `screens/Ob5-Routine.dc.html` | `png/Ob5-Routine.png` |
| S15 복약 일정 | `screens/Medication.dc.html` | `png/Medication.png` |
| S04 알림 권한 | `screens/Ob7-Notify.dc.html` | `png/Ob7-Notify.png` |
| S18 화면 테마 | `screens/Ob8-Theme.dc.html` | `png/Ob8-Theme.png` |
| S05 홈 | `screens/Main.dc.html` | `png/Main.png` |
| S06 혈당 기록 | `screens/Glucose.dc.html` | `png/Glucose.png` |
| S06 낮은 수치 안내 | `screens/Glucose-Low.dc.html` | `png/Glucose-Low.png` |
| S07 식사 기록 | `screens/Meal.dc.html` | `png/Meal.png` |
| S08 운동 기록 | `screens/Exercise.dc.html` | `png/Exercise.png` |
| S09 타임라인 | `screens/Timeline.dc.html` | `png/Timeline.png` |
| S10 인사이트 목록 | `screens/Insight-List.dc.html` | `png/Insight-List.png` |
| S10 인사이트 상세 | `screens/Insight.dc.html` | `png/Insight.png` |
| S11 실험 제안 | `screens/Mission-Suggest.dc.html` | `png/Mission-Suggest.png` |
| S11 실험 진행 | `screens/Mission-Progress.dc.html` | `png/Mission-Progress.png` |
| S11 실험 결과 | `screens/Mission.dc.html` | `png/Mission.png` |
| N02 · N03 아침 알림 | `screens/Push.dc.html` | `png/Push.png` |
| N01 끼니 확인 · 식후 알림 | `screens/Push-Meal.dc.html` | `png/Push-Meal.png` |
| S12 주간 대시보드 | `screens/Dashboard.dc.html` | `png/Dashboard.png` |
| S13 마이 · 설정 | `screens/My.dc.html` | `png/My.png` |
| S14 다시 시작 | `screens/Comeback.dc.html` | `png/Comeback.png` |
| S16 방 꾸미기 | `screens/Room.dc.html` | `png/Room.png` |
| S17 상점 | `screens/Shop.dc.html` | `png/Shop.png` |
| 말랑이 터치 · 드래그 프로토타입 | `screens/Mallang-Proto.dc.html` | `png/Mallang-Proto.png` |
