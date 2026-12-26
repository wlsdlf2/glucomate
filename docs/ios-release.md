# App Store 함께 출시: 남은 작업

2026-12-24 기준. Android만 보고 만든 것이 있어 iOS에서 더 해야 하는 일을 모았다.

## 0. 먼저 정할 것: 개발자 계정 유형 (두 스토어 공통)

| 스토어 | 확인한 내용 |
| --- | --- |
| Apple | 심사 지침 5.1.1(ix): 의료처럼 규제가 강한 분야나 민감한 정보가 필요한 앱은 **법인이 제출해야 하고 개인 개발자는 안 된다**는 취지 (원문 인용은 요약으로만 확인). 조직 등록은 법인 + D-U-N-S가 필요하고, **개인사업자는 개인으로 등록**하라고 안내 |
| Google Play | "Health apps, such as medical apps and human subjects research apps"는 **조직 계정** 필수. 조직 계정은 D-U-N-S 필요. 혈당 · 당뇨 기록 앱은 건강 선언의 "Medical > Diseases and Conditions Management"에 당뇨가 예시로 나옴. 이 분류가 조직 계정 대상인지, 개인사업자가 조직이 될 수 있는지는 공식 문서에 없음 |

- 개인 계정으로 내면 **거절될 수 있다.** 해석과 결정은 사용자 몫
- 확인 방법: Apple Developer Support와 Google Play 지원에 "혈당 기록(웰니스) 앱을 개인 · 개인사업자 계정으로 낼 수 있는지" 문의 (무료). 계정 결제는 답을 받은 뒤
- 선택지: ① 법인 설립 후 조직 계정 ② 문의 결과가 가능하면 개인 계정 ③ iOS 또는 양쪽 출시를 미룸

출처: [Apple 심사 지침](https://developer.apple.com/app-store/review/guidelines/) · [Apple 조직 등록](https://developer.apple.com/programs/enroll/) · [D-U-N-S](https://developer.apple.com/support/D-U-N-S/) · [Play 계정 유형](https://support.google.com/googleplay/android-developer/answer/13634885) · [Play 건강 앱 분류](https://support.google.com/googleplay/android-developer/answer/14738291)

## 1. 계정 없이 할 수 있는 것

2026-12-26에 만든 것. **실제 Apple 키 · iPhone으로는 확인하지 않았다.**

| 작업 | 상태 |
| --- | --- |
| Apple 로그인 | 서버 토큰 검증, iOS 앱 버튼, entitlement. 버튼은 Apple 로고 · Google G 적용. **카카오 말풍선 심볼은 [카카오 리소스 다운로드](https://developers.kakao.com/tool/resource/login)(로그인 필요)에서 받아 넣어야 출시 가능** (Android도 해당) |
| 탈퇴 때 Apple 토큰 폐기 | 됨. 키(`APPLE_*`, `deploy/.env.example`)를 넣어야 동작 |
| Apple 알림 수신 주소 | `https://{도메인}/api/v1/auth/apple/notifications`. Apple 계정 삭제 알림이 오면 데이터를 지우고, 연결 해제 알림은 로그아웃만 |
| 아이폰 전용 | 됨 |
| 개인정보 매니페스트 | `ios/Runner/PrivacyInfo.xcprivacy` (`docs/store/data-safety.md`와 같게) . 제출 전에 Xcode의 Privacy Report로 플러그인 매니페스트까지 합친 결과를 확인 |
| 약관 · 처리방침 | 게시 주소가 정해지면 빌드 값으로 넣으면 앱에 링크가 보임 |

### 암호화 수출 규정 (답은 직접 정한다)

앱이 쓰는 암호화: HTTPS, 기기의 못 보낸 기록을 암호화하는 SQLCipher(AES-256), 키체인. 모두 표준 알고리즘이고 자체 알고리즘은 없다.
App Store Connect의 암호화 질문(또는 `Info.plist`의 `ITSAppUsesNonExemptEncryption`)은 **법적 신고**라 값을 넣지 않았다. SQLCipher처럼 운영체제 밖의 표준 암호화를 담은 앱이 면제인지는 [Apple 안내](https://developer.apple.com/documentation/security/complying-with-encryption-export-regulations)를 보고 정한다.

## 2. Apple Developer 계정($99/년)이 있어야 하는 것

| 작업 | 내용 |
| --- | --- |
| 로그인 설정 | Bundle ID `com.glucomate`, 카카오 iOS 플랫폼, Google iOS 클라이언트, URL 스킴 |
| 푸시 | APNs 키를 Firebase에 등록, `GoogleService-Info.plist`(커밋 제외), 권한(entitlement) |
| 서명 · 배포 | CI에서 서명해 TestFlight에 올리기. 비밀값은 GitHub Secrets |
| 알림에서 바로 기록 | iOS에는 버튼이 없음 (지금은 알림을 눌러 앱에서 적음) |
| 스토어 등록 | 처리방침 · 지원 URL, 개인정보 라벨, 스크린샷, 심사용 로그인 방법 |

**iPhone에서 시험해야** 로그인과 알림이 되는지 알 수 있다.

## 지금 확인된 것

- 서명 없는 iOS 릴리스 빌드 성공 (`.github/workflows/ios-build.yml`, 2026-12-24). 컴파일만 확인한 것이고 실행은 확인하지 않음
- 일부 플러그인이 Swift Package Manager를 지원하지 않는다는 경고가 있음. Flutter를 올릴 때 다시 확인
