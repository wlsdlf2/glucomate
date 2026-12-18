import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/user/timezone_sync.dart';
import 'package:glucomate/features/user/user_api.dart';
import 'package:mocktail/mocktail.dart';

class _MockUserApi extends Mock implements UserApi {}

void main() {
  late _MockUserApi userApi;

  setUp(() {
    userApi = _MockUserApi();
    when(() => userApi.updateTimezone(any())).thenAnswer((_) async {});
  });

  TimezoneSync sync(String? device) =>
      TimezoneSync(userApi: userApi, deviceTimezone: () async => device);

  test('기기 타임존이 프로필과 같으면 저장하지 않는다', () async {
    when(() => userApi.timezone()).thenAnswer((_) async => 'Asia/Seoul');

    await sync('Asia/Seoul').run();

    verifyNever(() => userApi.updateTimezone(any()));
  });

  test('기기 타임존이 프로필과 다르면 기기 값으로 저장한다', () async {
    when(() => userApi.timezone()).thenAnswer((_) async => 'Asia/Seoul');

    await sync('America/Los_Angeles').run();

    verify(() => userApi.updateTimezone('America/Los_Angeles')).called(1);
  });

  for (final device in [null, '']) {
    test(
      '기기 타임존을 읽지 못하면(${device == null ? 'null' : '빈 값'}) 아무것도 하지 않는다',
      () async {
        await sync(device).run();

        verifyNever(() => userApi.timezone());
        verifyNever(() => userApi.updateTimezone(any()));
      },
    );
  }

  test('기기 타임존을 읽다 예외가 나도 앱 시작을 막지 않는다', () async {
    final failing = TimezoneSync(
      userApi: userApi,
      deviceTimezone: () async => throw Exception('plugin'),
    );

    await expectLater(failing.run(), completes);
    verifyNever(() => userApi.updateTimezone(any()));
  });

  test('서버가 저장을 거절해도(예: 고정 오프셋 400) 앱 시작을 막지 않는다', () async {
    when(() => userApi.timezone()).thenAnswer((_) async => 'Asia/Seoul');
    when(() => userApi.updateTimezone(any())).thenThrow(
      const ServerException(
        statusCode: 400,
        code: 'VALIDATION_FAILED',
        message: '입력값을 확인해 주세요.',
      ),
    );

    await expectLater(sync('Etc/GMT-9').run(), completes);
  });

  test('네트워크 오류여도 앱 시작을 막지 않는다', () async {
    when(() => userApi.timezone()).thenThrow(const NetworkException());

    await expectLater(sync('Europe/Paris').run(), completes);
  });
}
