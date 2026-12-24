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

| 작업 | 내용 |
| --- | --- |
| Apple 로그인 | 외부 로그인(카카오 · Google)을 쓰면 동등한 선택지가 필요 (지침 4.8). 서버 토큰 검증과 앱 버튼 |
| 탈퇴 때 Apple 토큰 폐기 | Apple 로그인을 쓰면 REST API로 토큰을 폐기해야 함. 코드는 먼저, 실제 키는 계정 뒤 |
| Apple 알림 수신 주소 | 한국 개발자는 Services ID를 등록할 때 서버 간 알림 주소 필요 |
| 아이폰 전용으로 | 지금은 iPad 포함(`TARGETED_DEVICE_FAMILY = "1,2"`). 빼면 iPad 화면 · 스크린샷이 필요 없음 |
| 개인정보 매니페스트 · 수출 규정 | `PrivacyInfo.xcprivacy`, 암호화(SQLCipher) 신고 항목 확인 |
| 약관 · 처리방침 | Apple 로그인 추가, 앱 안 링크 (게시 뒤) |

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
