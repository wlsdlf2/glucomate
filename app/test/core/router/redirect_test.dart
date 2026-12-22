import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/router/app_router.dart';
import 'package:glucomate/core/router/redirect.dart';
import 'package:glucomate/features/auth/session.dart';
import 'package:glucomate/features/my/withdraw_screen.dart';
import 'package:glucomate/features/medication/medication_schedule_screen.dart';

void main() {
  // (세션 상태, 지금 위치) → 보낼 곳 (null이면 그대로)
  final cases = <(SessionStatus, String, String?)>[
    // 시작할 때 토큰 · 동의를 확인하는 동안은 시작 화면
    (SessionStatus.checking, Routes.today, Routes.splash),
    (SessionStatus.checking, Routes.splash, null),
    // 로그인 안 함 → 어디서든 로그인
    (SessionStatus.signedOut, Routes.today, Routes.login),
    (SessionStatus.signedOut, Routes.records, Routes.login),
    (SessionStatus.signedOut, Routes.consent, Routes.login),
    (SessionStatus.signedOut, Routes.splash, Routes.login),
    (SessionStatus.signedOut, Routes.login, null),
    // 필수 동의 안 함 → 어디서든 동의
    (SessionStatus.needsConsent, Routes.today, Routes.consent),
    (SessionStatus.needsConsent, Routes.login, Routes.consent),
    (SessionStatus.needsConsent, Routes.consent, null),
    // 다시 동의하지 않는 사람도 탈퇴할 수 있다
    (SessionStatus.needsConsent, withdrawPath, null),
    // 온보딩 전 → 어디서든 온보딩 (온보딩 중에 여는 복약 일정은 그대로)
    (SessionStatus.needsOnboarding, Routes.today, Routes.onboarding),
    (SessionStatus.needsOnboarding, Routes.consent, Routes.onboarding),
    (SessionStatus.needsOnboarding, Routes.onboarding, null),
    (SessionStatus.needsOnboarding, medicationPath, null),
    // 준비됨 → 시작 · 로그인 · 동의 · 온보딩 화면이면 오늘로, 나머지는 그대로
    (SessionStatus.ready, Routes.onboarding, Routes.today),
    (SessionStatus.ready, Routes.splash, Routes.today),
    (SessionStatus.ready, Routes.login, Routes.today),
    (SessionStatus.ready, Routes.consent, Routes.today),
    (SessionStatus.ready, Routes.today, null),
    (SessionStatus.ready, Routes.records, null),
    (SessionStatus.ready, Routes.my, null),
  ];

  for (final (status, location, expected) in cases) {
    test('${status.name} 상태에서 $location → ${expected ?? '그대로'}', () {
      expect(redirectFor(status, location), expected);
    });
  }
}
