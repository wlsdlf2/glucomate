import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/config/app_config.dart';

void main() {
  group('서버 주소', () {
    test('개발 빌드에서 값이 없으면 에뮬레이터에서 본 PC 주소를 쓴다', () {
      expect(
        AppConfig.resolveApiBaseUrl(release: false, defined: ''),
        'http://10.0.2.2:8080/api/v1',
      );
    });

    test('개발 빌드에서는 http 주소도 그대로 쓴다', () {
      expect(
        AppConfig.resolveApiBaseUrl(
          release: false,
          defined: 'http://10.0.2.2:8081/api/v1',
        ),
        'http://10.0.2.2:8081/api/v1',
      );
    });

    test('릴리스 빌드에서 https 주소는 그대로 쓴다', () {
      expect(
        AppConfig.resolveApiBaseUrl(
          release: true,
          defined: 'https://api.glucomate.app/api/v1',
        ),
        'https://api.glucomate.app/api/v1',
      );
    });

    test('릴리스 빌드에서 값이 없으면 앱이 시작하지 않는다', () {
      expect(
        () => AppConfig.resolveApiBaseUrl(release: true, defined: ''),
        throwsStateError,
      );
    });

    test('릴리스 빌드에서 http 주소면 앱이 시작하지 않는다 (건강정보를 평문으로 보내지 않게)', () {
      expect(
        () => AppConfig.resolveApiBaseUrl(
          release: true,
          defined: 'http://api.glucomate.app/api/v1',
        ),
        throwsStateError,
      );
    });
  });

  group('개발용 로그인', () {
    test('릴리스 빌드에서는 켜도 꺼진다', () {
      expect(AppConfig.resolveDevLogin(release: true, defined: true), isFalse);
    });

    test('개발 빌드에서 켜면 켜진다', () {
      expect(AppConfig.resolveDevLogin(release: false, defined: true), isTrue);
    });

    test('개발 빌드라도 켜지 않으면 꺼져 있다', () {
      expect(
        AppConfig.resolveDevLogin(release: false, defined: false),
        isFalse,
      );
    });
  });
}
