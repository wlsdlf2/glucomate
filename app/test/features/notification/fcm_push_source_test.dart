import 'dart:async';

import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/notification/fcm_push_source.dart';
import 'package:glucomate/features/notification/push.dart';

/// firebase_messaging 대신 쓰는 가짜
class _FakeMessaging implements Messaging {
  _FakeMessaging({this.allowed = true, this.initial});

  final bool allowed;
  final Map<String, dynamic>? initial;
  final refresh = StreamController<String>.broadcast();
  final taps = StreamController<Map<String, dynamic>>.broadcast();

  @override
  Future<bool> requestPermission() async => allowed;

  @override
  Future<String?> getToken() async => 'tok-1';

  @override
  Stream<String> get tokenRefresh => refresh.stream;

  @override
  Future<Map<String, dynamic>?> initialMessage() async => initial;

  @override
  Stream<Map<String, dynamic>> get messageOpened => taps.stream;
}

void main() {
  test('알림을 허용하면 FCM 토큰을 준다', () async {
    expect(await FcmPushSource(_FakeMessaging()).token(), 'tok-1');
  });

  test('알림을 거부하면 토큰이 없다', () async {
    expect(await FcmPushSource(_FakeMessaging(allowed: false)).token(), isNull);
  });

  test('바뀐 토큰을 알려 준다', () async {
    final messaging = _FakeMessaging();
    final changes = <String>[];
    FcmPushSource(messaging).tokenChanges.listen(changes.add);

    messaging.refresh.add('tok-2');
    await pumpEventQueue();

    expect(changes, ['tok-2']);
  });

  test('앱이 꺼진 상태에서 누른 알림을 먼저 주고, 그 뒤에 누른 알림을 이어서 준다', () async {
    final messaging = _FakeMessaging(initial: {'type': 'FASTING'});
    final opened = <Map<String, String>>[];
    FcmPushSource(messaging).opened.listen(opened.add);
    await pumpEventQueue();

    messaging.taps.add({'type': 'MEAL_CHECK', 'mealType': 'LUNCH'});
    await pumpEventQueue();

    expect(opened, [
      {'type': 'FASTING'},
      {'type': 'MEAL_CHECK', 'mealType': 'LUNCH'},
    ]);
  });

  test('Firebase를 켤 수 없으면(설정 파일 없음) 푸시 없이 동작한다', () async {
    final source = await createPushSource(() async => throw Exception('no config'));

    expect(source, isA<NoPushSource>());
  });

  test('Firebase를 켤 수 있으면 FCM을 쓴다', () async {
    final source = await createPushSource(() async => _FakeMessaging());

    expect(source, isA<FcmPushSource>());
  });
}
