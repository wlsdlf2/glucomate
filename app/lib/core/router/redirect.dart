import '../../features/auth/session.dart';
import 'app_router.dart';

/// 세션 상태와 지금 위치로 보낼 곳을 정한다. null이면 그대로.
String? redirectFor(SessionStatus status, String location) {
  final target = switch (status) {
    SessionStatus.checking => Routes.splash,
    SessionStatus.signedOut => Routes.login,
    SessionStatus.needsConsent => Routes.consent,
    SessionStatus.ready => _entryScreens.contains(location) ? Routes.today : location,
  };
  return target == location ? null : target;
}

const _entryScreens = {Routes.splash, Routes.login, Routes.consent};
