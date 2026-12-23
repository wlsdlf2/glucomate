import 'dart:async';

import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/notification/notification_api.dart';
import 'package:glucomate/features/notification/push.dart';
import 'package:mocktail/mocktail.dart';

class _MockNotificationApi extends Mock implements NotificationApi {}

class _FakeSource implements PushSource {
  _FakeSource(this._token);

  final String? _token;
  final refresh = StreamController<String>.broadcast();

  @override
  Stream<String> get tokenChanges => refresh.stream;

  @override
  Future<void> requestPermission() async {}

  @override
  void postponePermission() {}

  int asked = 0;

  @override
  Future<String?> existingToken() async => _token;

  @override
  Future<String?> token() async {
    asked++;
    return _token;
  }

  @override
  Stream<Map<String, String>> get opened => const Stream.empty();
}

void main() {
  late _MockNotificationApi api;

  setUp(() {
    api = _MockNotificationApi();
    when(() => api.registerToken(any(), any())).thenAnswer((_) async {});
    when(() => api.deleteToken(any())).thenAnswer((_) async {});
  });

  test('토큰이 있으면 플랫폼과 함께 등록하고, 로그아웃 전에 지운다', () async {
    final devices = DeviceRegistration(api: api, source: _FakeSource('tok-1'), platform: 'ANDROID');

    await devices.register();
    await devices.unregister();

    verify(() => api.registerToken('ANDROID', 'tok-1')).called(1);
    verify(() => api.deleteToken('tok-1')).called(1);
  });

  test('토큰이 없으면(Firebase 설정 전) 등록도 지우기도 하지 않는다', () async {
    final devices = DeviceRegistration(api: api, source: const NoPushSource(), platform: 'ANDROID');

    await devices.register();
    await devices.unregister();

    verifyNever(() => api.registerToken(any(), any()));
    verifyNever(() => api.deleteToken(any()));
  });

  test('등록 · 지우기가 실패해도 예외를 던지지 않는다 (로그인 · 로그아웃을 막지 않게)', () async {
    when(() => api.registerToken(any(), any())).thenThrow(Exception('offline'));
    when(() => api.deleteToken(any())).thenThrow(Exception('offline'));
    final devices = DeviceRegistration(api: api, source: _FakeSource('tok-1'), platform: 'IOS');

    await devices.register();
    await devices.unregister();
  });

  test('앱을 다시 켠 뒤 로그아웃해도 권한을 묻는 조회 없이 토큰을 지운다', () async {
    final source = _FakeSource('tok-1');

    await DeviceRegistration(api: api, source: source, platform: 'ANDROID').unregister();

    expect(source.asked, 0);
    verify(() => api.deleteToken('tok-1')).called(1);
  });

  test('토큰이 바뀌면 새 토큰을 등록하고, 로그아웃 때는 새 토큰을 지운다', () async {
    final source = _FakeSource('tok-1');
    final devices = DeviceRegistration(api: api, source: source, platform: 'ANDROID');
    await devices.register();

    source.refresh.add('tok-2');
    await pumpEventQueue();
    await devices.unregister();

    verify(() => api.registerToken('ANDROID', 'tok-2')).called(1);
    verify(() => api.deleteToken('tok-2')).called(1);
  });

  test('로그아웃한 뒤에 바뀐 토큰은 등록하지 않는다', () async {
    final source = _FakeSource('tok-1');
    final devices = DeviceRegistration(api: api, source: source, platform: 'ANDROID');
    await devices.register();
    await devices.unregister();

    source.refresh.add('tok-2');
    await pumpEventQueue();

    verifyNever(() => api.registerToken('ANDROID', 'tok-2'));
  });
}
