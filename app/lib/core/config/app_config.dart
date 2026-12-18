import 'package:flutter/foundation.dart';

/// 빌드할 때 `--dart-define`으로 받는 설정.
///
/// 예: `flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8081/api/v1 --dart-define=DEV_LOGIN=true`
abstract final class AppConfig {
  /// 서버 주소. 릴리스 빌드에서 없거나 https가 아니면 앱이 시작하지 않는다 ([check])
  static final apiBaseUrl = resolveApiBaseUrl(
    release: kReleaseMode,
    defined: const String.fromEnvironment('API_BASE_URL'),
  );

  /// 개발용 로그인(`fake-{id}`) 버튼을 보일지. 릴리스 빌드에서는 항상 꺼진다
  static final devLogin = resolveDevLogin(release: kReleaseMode, defined: const bool.fromEnvironment('DEV_LOGIN'));

  /// 시작할 때 설정을 확인한다. 틀리면 [StateError]
  static void check() => apiBaseUrl;

  /// 개발 빌드 기본값: Android 에뮬레이터에서 본 PC의 8080 포트
  static const _devDefaultApiBaseUrl = 'http://10.0.2.2:8080/api/v1';

  @visibleForTesting
  static String resolveApiBaseUrl({required bool release, required String defined}) {
    if (!release) return defined.isEmpty ? _devDefaultApiBaseUrl : defined;
    if (defined.isEmpty) throw StateError('릴리스 빌드에는 API_BASE_URL이 필요합니다.');
    if (Uri.tryParse(defined)?.scheme != 'https') throw StateError('릴리스 빌드의 API_BASE_URL은 https여야 합니다.');
    return defined;
  }

  @visibleForTesting
  static bool resolveDevLogin({required bool release, required bool defined}) => !release && defined;
}
