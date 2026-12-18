/// 빌드할 때 `--dart-define`으로 받는 설정.
///
/// 예: `flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8081/api/v1 --dart-define=DEV_LOGIN=true`
abstract final class AppConfig {
  /// 서버 주소. 기본값은 Android 에뮬레이터에서 본 PC의 8080 포트
  static const apiBaseUrl = String.fromEnvironment('API_BASE_URL', defaultValue: 'http://10.0.2.2:8080/api/v1');

  /// 개발용 로그인(`fake-{id}`) 버튼을 보일지. 운영 빌드에서는 켜지 않는다
  static const devLogin = bool.fromEnvironment('DEV_LOGIN');
}
