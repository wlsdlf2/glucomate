import 'dart:async';

import 'package:firebase_core/firebase_core.dart';
import 'package:firebase_messaging/firebase_messaging.dart';
import 'package:flutter/foundation.dart';

import 'local_notifications.dart';
import 'push.dart';

/// firebase_messaging에서 쓰는 것만 (테스트에서 바꿔 끼움)
abstract class Messaging {
  Future<bool> requestPermission();
  Future<String?> getToken();
  Stream<String> get tokenRefresh;

  /// 앱이 꺼진 상태에서 눌러 연 알림의 데이터
  Future<Map<String, dynamic>?> initialMessage();

  /// 앱이 뒤에 있을 때 누른 알림의 데이터
  Stream<Map<String, dynamic>> get messageOpened;
}

class FirebaseMessagingAdapter implements Messaging {
  FirebaseMessagingAdapter(this._messaging);

  final FirebaseMessaging _messaging;

  @override
  Future<bool> requestPermission() async {
    final status = (await _messaging.requestPermission()).authorizationStatus;
    return status == AuthorizationStatus.authorized || status == AuthorizationStatus.provisional;
  }

  // 새 방식(register · 설치 ID)은 서버 발송 대상도 바꿔야 해서 토큰 API를 쓴다 (docs/decisions.md)
  @override
  // ignore: deprecated_member_use
  Future<String?> getToken() => _messaging.getToken();

  @override
  // ignore: deprecated_member_use
  Stream<String> get tokenRefresh => _messaging.onTokenRefresh;

  // Android는 data 메시지라 앱이 그린 알림을 누른다. FCM 쪽은 OS가 보여 주는 iOS용
  @override
  Future<Map<String, dynamic>?> initialMessage() async =>
      await LocalNotifications.instance.launchData() ?? (await _messaging.getInitialMessage())?.data;

  @override
  Stream<Map<String, dynamic>> get messageOpened {
    final opened = StreamController<Map<String, dynamic>>();
    final subscriptions = [
      LocalNotifications.instance.taps.listen(opened.add),
      FirebaseMessaging.onMessageOpenedApp.listen((m) => opened.add(m.data)),
    ];
    opened.onCancel = () async {
      for (final subscription in subscriptions) {
        await subscription.cancel();
      }
    };
    return opened.stream;
  }
}

/// 설정 파일(google-services.json)이 없으면 예외
Future<Messaging> initFirebaseMessaging() async {
  await Firebase.initializeApp();
  await LocalNotifications.instance.initialize();
  FirebaseMessaging.onBackgroundMessage(onBackgroundMessage);
  // 앱을 보고 있을 때도 보여 준다
  FirebaseMessaging.onMessage.listen((message) => unawaited(showRemoteAlarm(message.data)));
  return FirebaseMessagingAdapter(FirebaseMessaging.instance);
}

Future<PushSource> createPushSource(Future<Messaging> Function() init) async {
  try {
    return FcmPushSource(await init());
  } catch (e) {
    // 설정 파일이 없는 것과 다른 실패를 개발 중에 가려 볼 수 있게 (예외 종류만)
    if (kDebugMode) debugPrint('푸시를 켤 수 없음: ${e.runtimeType}');
    return const NoPushSource();
  }
}

class FcmPushSource implements PushSource {
  FcmPushSource(this._messaging);

  final Messaging _messaging;
  bool _postponed = false;

  @override
  void postponePermission() => _postponed = true;

  @override
  Future<void> requestPermission() async {
    _postponed = false;
    await _messaging.requestPermission();
  }

  @override
  Future<String?> token() async {
    if (_postponed || !await _messaging.requestPermission()) return null;
    return _messaging.getToken();
  }

  @override
  Future<String?> existingToken() => _messaging.getToken();

  @override
  Stream<String> get tokenChanges => _messaging.tokenRefresh;

  @override
  Stream<Map<String, String>> get opened async* {
    final initial = await _messaging.initialMessage();
    if (initial != null) yield _strings(initial);
    yield* _messaging.messageOpened.map(_strings);
  }

  static Map<String, String> _strings(Map<String, dynamic> data) => data.map((k, v) => MapEntry(k, '$v'));
}
