# app

글루코메이트 Flutter 앱 (Android · iOS). 버전과 라이브러리 선택은 `docs/decisions.md`, 화면 디자인은 `docs/design/`.

## 처음 한 번

- Flutter 3.50.3 stable 설치, Android Studio에서 Android SDK · 에뮬레이터 준비
- `flutter doctor`로 확인
- 첫 빌드에서 "sdkmanager did not install NDK …"로 실패하면 NDK를 직접 설치: `sdkmanager "ndk;<버전>"` (버전은 에러 메시지에 나옴, `cmd`에서 실행해야 `;`가 쪼개지지 않음)

## 명령어 (`app/`에서)

| 하는 일 | 명령 |
| --- | --- |
| 의존성 받기 | `flutter pub get` |
| 에뮬레이터 켜기 | `flutter emulators --launch <id>` |
| 실행 (로컬 서버) | `flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080/api/v1 --dart-define=DEV_LOGIN=true` |
| 테스트 | `flutter test` |
| 정적 분석 | `flutter analyze` |
| 포맷 | `dart format lib test` (한 줄 120자, CI가 확인) |

- 서버 포트를 바꿨으면(`.env`의 `SERVER_PORT`) `API_BASE_URL`의 포트도 바꾼다. `10.0.2.2`는 에뮬레이터에서 본 PC 주소
- `DEV_LOGIN=true`는 개발용 로그인을 보인다(아이디를 넣으면 `fake-{아이디}`로 로그인, 서버 local · dev 프로필에서만 통과). 릴리스 빌드에서는 넣어도 꺼진다
- 서버 API는 모두 `/api/v1` 아래라 `API_BASE_URL`도 `/api/v1`로 끝난다

## 폴더

- `lib/core/` 여러 화면이 함께 쓰는 것: `api`(서버 호출 · 에러), `config`(빌드 값), `router`, `theme`(디자인 토큰), `widgets`(공통 버튼 · 칩)
- `lib/features/` 기능별 화면 · 상태 · API
- `assets/fonts/` Do Hyeon, Noto Sans KR (OFL)
