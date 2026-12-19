import '../../features/auth/session.dart';
import '../../features/medication/medication_schedule_screen.dart';
import 'app_router.dart';

/// 세션 상태와 지금 위치로 보낼 곳을 정한다. null이면 그대로.
String? redirectFor(SessionStatus status, String location) {
  final target = switch (status) {
    SessionStatus.checking => Routes.splash,
    SessionStatus.signedOut => Routes.login,
    SessionStatus.needsConsent => Routes.consent,
    // 온보딩 중 '약이 있어요'에서 복약 일정을 연다
    SessionStatus.needsOnboarding => location == medicationPath ? location : Routes.onboarding,
    SessionStatus.ready => _entryScreens.contains(location) ? Routes.today : location,
  };
  return target == location ? null : target;
}

const _entryScreens = {Routes.splash, Routes.login, Routes.consent, Routes.onboarding};
